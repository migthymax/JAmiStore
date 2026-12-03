package com.amisphere;

import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.IOException;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.amisphere.market.CartEntry;
import com.amisphere.market.Market;
import com.amisphere.market.Market.UserUpdateListener;
import com.amisphere.market.User;

public class CartFrame extends JFrame implements UserUpdateListener {

	/**
	 * Auto generated serialUID
	 */
	private static final long serialVersionUID = -1685483844442781409L;

	/**
	 * {@link Logger} for logging proposes.
	 */
	@SuppressWarnings( "unused" )
	transient final static private Logger logger = LogManager.getLogger();

	private final NumberFormat priceFormat = NumberFormat.getNumberInstance();

	private final CategoriesPanel<CartEntry> cartPanel;

	private final JButton checkoutCart;

	private final JButton removeAllfromCart;

	CartFrame( final Market market ) throws IOException {
		market.addUserUpdateListener( this );

		this.cartPanel = new CategoriesPanel<>( market,Sort.forCart(),new CartEntryCellRenderer( market ) );

		final Container content = getContentPane();
		content.setLayout( new BorderLayout() );
		content.setMinimumSize( new Dimension( 1200,800 ) );
		content.add( BorderLayout.CENTER,this.cartPanel );

		this.checkoutCart = new JButton( "Checkout" );
		this.checkoutCart.setToolTipText( "Checkout the cart" );
		this.checkoutCart.setHorizontalAlignment( SwingConstants.CENTER );
		this.checkoutCart.setEnabled( false );

		final JButton removeFromCart = new JButton( "Remove" );
		removeFromCart.setToolTipText( "Remove entry from cart" );
		removeFromCart.setHorizontalAlignment( SwingConstants.CENTER );
		removeFromCart.setEnabled( false );

		this.removeAllfromCart = new JButton( "Clear cart" );
		this.removeAllfromCart.setToolTipText( "Clear cart" );
		this.removeAllfromCart.setHorizontalAlignment( SwingConstants.CENTER );
		this.removeAllfromCart.setEnabled( false );

		final JPanel actions = new JPanel( new FlowLayout( SwingConstants.CENTER,5,0 ) );
		actions.setOpaque( false );
		actions.add( this.checkoutCart );
		actions.add( removeFromCart );
		actions.add( this.removeAllfromCart );
		add( BorderLayout.SOUTH,actions );

		this.cartPanel.addListSelectionListener( event -> removeFromCart.setEnabled( this.cartPanel.getSelectedValue() != null ) );

		removeFromCart.addActionListener( event -> Ui.run( this,"Remove from cart",() -> market.removeFromCart( this.cartPanel.getSelectedValue() ) ) );

		this.removeAllfromCart.addActionListener( event -> Ui.run( this,"Clear cart",() -> {
			final List<String> problems = new ArrayList<>();
			for( final CartEntry entry : market.requireUser().getCart() )
				try {
					market.removeFromCart( entry );
				}
				catch( IOException | RuntimeException ex ) {
					problems.add( entry.getName() + ": " + Ui.describe( ex ) );
				}

			if( !problems.isEmpty() )
				throw new IOException( "Some entries could not be removed:\n" + String.join( "\n",problems ) );
		} ) );

		this.checkoutCart.addActionListener( event -> Ui.run( this,"Checkout",() -> checkout( market ) ) );

		pack();

		userUpdate( market,market.getUser() );
	}

	private void checkout( final Market market ) throws IOException {
		// Top up first if needed: the store's web page takes the payment,
		// then the account is reloaded to see the new balance.
		while( market.requireUser().getCredits() < market.requireUser().getCartCredits() ) {
			final JPanel panel = new JPanel( new GridLayout( 0,1,2,2 ) );
			panel.add( new JLabel( "Your balance isn't sufficient for your cart",SwingConstants.LEFT ) );
			final JButton launch = new JButton( "Launch browser to continue with checkout..." );
			launch.addActionListener( e -> Ui.run( CartFrame.this,"Open checkout page",market::checkoutCart ) );
			panel.add( launch );
			panel.add( new JLabel( "After finishing the checkout in the browser, press OK to continue.",SwingConstants.LEFT ) );

			if( JOptionPane.showConfirmDialog( CartFrame.this,panel,"Checkout",JOptionPane.OK_CANCEL_OPTION ) != JOptionPane.OK_OPTION )
				return;

			market.refresh();
		}

		market.buyCart();
	}

	@Override
	public void userUpdate( final Market market,final Optional<User> user ) {
		if( user.isEmpty() ) {
			setTitle( "Cart" );
			this.cartPanel.updateProducts( List.of() );
			this.checkoutCart.setEnabled( false );
			this.checkoutCart.setText( "Checkout" );
			this.removeAllfromCart.setEnabled( false );
			return;
		}

		final User u = user.get();
		setTitle( MessageFormat.format( "{0}''s cart",u.getNickname() ) );

		this.cartPanel.updateProducts( u.getCart() );

		this.checkoutCart.setEnabled( !u.getCart().isEmpty() );
		this.removeAllfromCart.setEnabled( !u.getCart().isEmpty() );
		this.checkoutCart.setText( MessageFormat.format( "Checkout (Total: {0} {1})",u.getCurrency().getSymbol(),this.priceFormat.format( u.getCartSum() ) ) );
	}

}
