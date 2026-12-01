package com.amisphere;

import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.List;
import java.util.Optional;

import javax.swing.JButton;
import javax.swing.JFrame;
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

		final JPanel actions = new JPanel( new FlowLayout( SwingConstants.CENTER,5,0 ) );
		actions.setOpaque( false );
		actions.add( download );
		actions.add( orderHistory );
		add( BorderLayout.SOUTH,actions );

		this.purchasesPanel.addListSelectionListener( event -> download.setEnabled( this.purchasesPanel.getSelectedValue() != null ) );

		download.addActionListener( event -> Ui.run( this,"Download",() -> Ui.reveal( this,market.downloadPurchase( this.purchasesPanel.getSelectedValue() ) ) ) );

		orderHistory.addActionListener( event -> Ui.run( this,"Order history",() -> Ui.open( this,market.downloadPurchaseHistory().toFile() ) ) );

		pack();

		userUpdate( market,market.getUser() );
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
