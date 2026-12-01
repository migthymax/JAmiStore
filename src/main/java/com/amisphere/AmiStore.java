package com.amisphere;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsConfiguration;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.MouseInfo;
import java.awt.PointerInfo;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.io.IOException;
import java.text.MessageFormat;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.amisphere.market.Market;
import com.amisphere.market.Product;

public class AmiStore extends JFrame {

	/**
	 * Auto generated serialUID
	 */
	private static final long serialVersionUID = 5616917779342111130L;

	/**
	 * {@link Logger} for logging proposes.
	 */
	transient final static private Logger logger = LogManager.getLogger();

	final private Market market = new Market();

	final ProductPanel details;

	AmiStore() throws IOException {
		setTitle( MessageFormat.format( "J''AmiStore (server v{0})",this.market.getStoreVersion() ) );
		setDefaultCloseOperation( WindowConstants.EXIT_ON_CLOSE );
		setPreferredSize( new Dimension( 1000,700 ) );

		final Container content = getContentPane();
		content.setBackground( new Color( 32,32,32 ) );
		content.setLayout( new GridBagLayout() );

		final GridBagConstraints constraints = new GridBagConstraints();
		constraints.gridx = 0;
		constraints.gridy = 0;
		constraints.gridwidth = 2;
		constraints.gridheight = 1;
		constraints.anchor = GridBagConstraints.LINE_START;
		constraints.fill = GridBagConstraints.HORIZONTAL;
		constraints.insets = new Insets( 5,5,5,5 );

		final UserPanel user = new UserPanel( this.market );
		content.add( user,constraints );

		final MenuPanel menu = new MenuPanel( this.market );

		this.details = new ProductPanel( this.market );
		final JScrollPane detailsScrollPane = new JScrollPane( this.details );
		detailsScrollPane.setAlignmentX( Component.LEFT_ALIGNMENT );
		// The panel follows the viewport's width, so no horizontal bar. The
		// vertical bar stays put: if it came and went while switching products
		// the width would change under the wrapped text.
		detailsScrollPane.setHorizontalScrollBarPolicy( ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER );
		detailsScrollPane.setVerticalScrollBarPolicy( ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS );
		detailsScrollPane.getVerticalScrollBar().setUnitIncrement( 16 );

		final JSplitPane splitPane = new JSplitPane( JSplitPane.HORIZONTAL_SPLIT,menu,detailsScrollPane );
		splitPane.setOneTouchExpandable( true );
		splitPane.setDividerLocation( 250 );

		menu.setMinimumSize( new Dimension( 300,800 ) );
		detailsScrollPane.setMinimumSize( new Dimension( 800,800 ) );

		constraints.gridy++;
		constraints.weightx = 1;
		constraints.weighty = 1;
		constraints.anchor = GridBagConstraints.PAGE_START;
		constraints.fill = GridBagConstraints.BOTH;

		content.add( splitPane,constraints );

		menu.addListSelectionListener( event -> {
			showProduct( menu.getSelectedValue() );
		} );
	}

	public void showProduct( final Product product ) {
		this.details.setProduct( product );
	}

	/**
	 * Centres the window in the usable area (without the taskbar) of the
	 * screen the mouse pointer is on, shrinking it first if it does not fit.
	 */
	static void centreOnScreen( final Window window ) {
		GraphicsConfiguration screen = window.getGraphicsConfiguration();
		final PointerInfo pointer = MouseInfo.getPointerInfo();
		if( pointer != null )
			screen = pointer.getDevice().getDefaultConfiguration();

		final Rectangle bounds = screen.getBounds();
		final Insets taskbar = Toolkit.getDefaultToolkit().getScreenInsets( screen );
		final Rectangle usable = new Rectangle( bounds.x + taskbar.left,bounds.y + taskbar.top,bounds.width - taskbar.left - taskbar.right,bounds.height - taskbar.top - taskbar.bottom );

		final int width = Math.min( window.getWidth(),usable.width );
		final int height = Math.min( window.getHeight(),usable.height );
		window.setBounds( usable.x + ( usable.width - width ) / 2,usable.y + ( usable.height - height ) / 2,width,height );
	}

	public static void main( final String[] args ) throws Throwable {
		// Last resort: anything that still escapes a handler is logged and shown.
		Thread.setDefaultUncaughtExceptionHandler( Ui::uncaught );

		SwingUtilities.invokeLater( () -> {
			try {
				final AmiStore amiStore = new AmiStore();
				amiStore.pack();
				centreOnScreen( amiStore );
				amiStore.setVisible( true );
			}
			catch( final Exception ex ) {
				logger.fatal( "J'AmiStore could not start",ex );
				JOptionPane.showMessageDialog( null,"J'AmiStore could not start:\n" + Ui.describe( ex ),"J'AmiStore",JOptionPane.ERROR_MESSAGE );
				// Windows built before the failure would keep the JVM alive.
				System.exit( 1 );
			}
		} );
	}
}
