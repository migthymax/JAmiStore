package com.amisphere;

import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.File;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.List;
import java.util.Optional;

import java.util.prefs.Preferences;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.amisphere.market.Market;
import com.amisphere.market.Market.UserUpdateListener;
import com.amisphere.market.Purchase;
import com.amisphere.market.User;

public class PurchasesFrame extends JFrame implements UserUpdateListener {

	/**
	 * Auto generated serialUID
	 */
	private static final long serialVersionUID = -1685483844442781409L;

	/**
	 * {@link Logger} for logging proposes.
	 */
	@SuppressWarnings( "unused" )
	transient final static private Logger logger = LogManager.getLogger();

	final private CategoriesPanel<Purchase> purchasesPanel;

	/**
	 * Settings kept between runs: the last folder saved to, and whether to
	 * open it after a download.
	 */
	private static final Preferences	settings		= Preferences.userNodeForPackage( PurchasesFrame.class );
	private static final String			LAST_FOLDER		= "download.lastFolder";
	private static final String			OPEN_FOLDER		= "download.openFolder";

	final private JCheckBox openFolder;

	PurchasesFrame( final Market market ) throws IOException {
		market.addUserUpdateListener( this );

		this.purchasesPanel = new CategoriesPanel<>( market,Sort.forPurchases(),new PurchaseCellRenderer() );

		final Container content = getContentPane();
		content.setLayout( new BorderLayout() );
		content.setMinimumSize( new Dimension( 900,800 ) );
		content.add( BorderLayout.CENTER,this.purchasesPanel );

		final JButton download = new JButton( "Download" );
		download.setToolTipText( "Download purchase" );
		download.setHorizontalAlignment( SwingConstants.CENTER );
		download.setEnabled( false );

		final JButton orderHistory = new JButton( "Order History" );
		orderHistory.setToolTipText( "Download order history as PDF" );
		orderHistory.setHorizontalAlignment( SwingConstants.CENTER );

		this.openFolder = new JCheckBox( "Open folder when downloaded",settings.getBoolean( OPEN_FOLDER,true ) );
		this.openFolder.setToolTipText( "Show the downloaded file in its folder as soon as it is saved" );
		this.openFolder.addActionListener( event -> settings.putBoolean( OPEN_FOLDER,this.openFolder.isSelected() ) );

		final JPanel actions = new JPanel( new FlowLayout( SwingConstants.CENTER,5,0 ) );
		actions.setOpaque( false );
		actions.add( download );
		actions.add( this.openFolder );
		actions.add( orderHistory );
		add( BorderLayout.SOUTH,actions );

		this.purchasesPanel.addListSelectionListener( event -> download.setEnabled( this.purchasesPanel.getSelectedValue() != null ) );

		download.addActionListener( event -> download( market,this.purchasesPanel.getSelectedValue() ) );

		orderHistory.addActionListener( event -> Background.run( this,"Order history","Downloading your order history...",// CRLF
				progress -> market.downloadPurchaseHistory( ( done,total ) -> {
					progress.bytes( done,total );
					return !progress.cancelled();
				} ),// CRLF
				pdf -> Ui.open( this,pdf.toFile() ) ) );

		pack();

		userUpdate( market,market.getUser() );
	}

	/**
	 * Asks the store for the file, asks where to save it, downloads it with
	 * progress, then says where it went. The network parts run in the
	 * background, so the application stays usable.
	 */
	private void download( final Market market,final Purchase purchase ) {
		if( purchase == null )
			return;

		Background.run( this,"Download","Asking the store for the " + purchase.getName() + " download...",// CRLF
				progress -> market.findDownloads( purchase ),// CRLF
				offered -> {
					final Market.Download found = chooseFile( purchase,offered );
					if( found == null )
						return;

					final File target = chooseTarget( found.fileName() );
					if( target == null )
						return;

					Background.run( this,"Download","Downloading " + found.fileName() + ( found.isSplit() ? " (" + found.parts().size() + " parts)" : "" ) + "...",// CRLF
							progress -> {
								market.download( found,target.toPath(),new Market.TransferListener() {

									private int part = 0;
									private int parts = 1;

									@Override
									public void part( final int index,final int count ) {
										this.part = index;
										this.parts = count;
									}

									@Override
									public boolean transferred( final long done,final long total ) {
										progress.bytes( done,total,this.part,this.parts );
										return !progress.cancelled();
									}
								} );
								return target;
							},// CRLF
							this::showSaved );
				} );
	}

	/**
	 * The file to download: the only one offered, or the one the user picks
	 * when the store offers several different files. (The parts of a split
	 * file count as one file.)
	 *
	 * @return the file, or null when the user cancelled
	 */
	private Market.Download chooseFile( final Purchase purchase,final List<Market.Download> offered ) {
		if( offered.size() == 1 )
			return offered.get( 0 );

		final String[] names = offered.stream().map( file -> file.fileName() + ( file.isSplit() ? " (" + file.parts().size() + " parts)" : "" ) ).toArray( String[]::new );
		final Object choice = JOptionPane.showInputDialog( this,"The store offers " + names.length + " files for " + purchase.getName() + ". Which one?","Download",JOptionPane.QUESTION_MESSAGE,null,names,names[ 0 ] );
		for( int index = 0;index < names.length;index++ )
			if( names[ index ].equals( choice ) )
				return offered.get( index );
		return null;
	}

	/**
	 * Asks where to save the file, starting in the last folder used (or the
	 * Downloads folder). Confirms before replacing a file.
	 *
	 * @return the chosen file, or null when the user cancelled
	 */
	private File chooseTarget( final String fileName ) {
		final JFileChooser chooser = new JFileChooser( saveFolder() );
		chooser.setDialogTitle( "Save " + fileName );
		chooser.setSelectedFile( new File( saveFolder(),fileName ) );

		while( chooser.showSaveDialog( this ) == JFileChooser.APPROVE_OPTION ) {
			final File chosen = chooser.getSelectedFile();
			if( chosen == null )
				return null;

			if( chosen.exists() && JOptionPane.showConfirmDialog( this,chosen.getName() + " already exists. Replace it?","Download",JOptionPane.YES_NO_OPTION,JOptionPane.WARNING_MESSAGE ) != JOptionPane.YES_OPTION )
				continue;

			if( chosen.getParentFile() != null )
				settings.put( LAST_FOLDER,chosen.getParentFile().getAbsolutePath() );
			return chosen;
		}

		return null;
	}

	/**
	 * The folder last saved to, else the user's Downloads folder, else their
	 * home folder.
	 */
	private static File saveFolder() {
		final String last = settings.get( LAST_FOLDER,null );
		if( last != null && new File( last ).isDirectory() )
			return new File( last );

		final File home = new File( System.getProperty( "user.home" ) );
		final File downloads = new File( home,"Downloads" );
		return downloads.isDirectory() ? downloads : home;
	}

	/**
	 * Opens the folder when the tickbox says so; otherwise says where the
	 * file went, with a button to open the folder.
	 */
	private void showSaved( final File file ) throws IOException {
		if( this.openFolder.isSelected() ) {
			Ui.reveal( this,file );
			return;
		}

		final String[] options = { "Show in folder","Close" };
		final int choice = JOptionPane.showOptionDialog( this,"Saved " + file.getName() + " (" + Background.size( file.length() ) + ") to\n" + file.getParent(),"Download complete",JOptionPane.DEFAULT_OPTION,JOptionPane.INFORMATION_MESSAGE,null,options,options[ 0 ] );
		if( choice == 0 )
			Ui.reveal( this,file );
	}

	@Override
	public void userUpdate( final Market market,final Optional<User> user ) {
		if( user.isEmpty() ) {
			setTitle( "Purchases" );
			this.purchasesPanel.updateProducts( List.of() );
			return;
		}

		setTitle( MessageFormat.format( "Purchases made by {0}",user.get().getNickname() ) );

		this.purchasesPanel.updateProducts( user.get().getPurchases() );
	}

}
