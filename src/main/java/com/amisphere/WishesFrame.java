package com.amisphere;

import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.ArrayList;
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
import com.amisphere.market.Product;
import com.amisphere.market.User;

public class WishesFrame extends JFrame implements UserUpdateListener {

	/**
	 * Auto generated serialUID
	 */
	private static final long serialVersionUID = -1685483844442781409L;

	/**
	 * {@link Logger} for logging proposes.
	 */
	@SuppressWarnings( "unused" )
	transient final static private Logger logger = LogManager.getLogger();

	final private CategoriesPanel<Product> whishesPanel;

	final private JButton addAllToCart;

	WishesFrame( final Market market ) throws IOException {
		market.addUserUpdateListener( this );

		this.whishesPanel = new CategoriesPanel<>( market,Sort.forProducts(),new ProductCellRenderer() );

		final Container content = getContentPane();
		content.setLayout( new BorderLayout() );
		content.setMinimumSize( new Dimension( 900,800 ) );
		content.add( BorderLayout.CENTER,this.whishesPanel );

		final JButton removeFromWishList = new JButton( "Remove" );
		removeFromWishList.setToolTipText( "Remove wish from list" );
		removeFromWishList.setHorizontalAlignment( SwingConstants.CENTER );
		removeFromWishList.setEnabled( false );

		final JButton addToCart = new JButton( "Move to cart" );
		addToCart.setToolTipText( "Move wish from list to cart" );
		addToCart.setHorizontalAlignment( SwingConstants.CENTER );
		addToCart.setEnabled( false );

		this.addAllToCart = new JButton( "Move all to cart" );
		this.addAllToCart.setToolTipText( "Move all wishes from list to cart" );
		this.addAllToCart.setHorizontalAlignment( SwingConstants.CENTER );
		this.addAllToCart.setEnabled( false );

		final JPanel actions = new JPanel( new FlowLayout( SwingConstants.CENTER,5,0 ) );
		actions.setOpaque( false );
		actions.add( removeFromWishList );
		actions.add( addToCart );
		actions.add( this.addAllToCart );
		add( BorderLayout.SOUTH,actions );

		this.whishesPanel.addListSelectionListener( event -> {
			removeFromWishList.setEnabled( this.whishesPanel.getSelectedValue() != null );
			addToCart.setEnabled( this.whishesPanel.getSelectedValue() != null );
		} );

		removeFromWishList.addActionListener( event -> Ui.run( this,"Remove from wish list",() -> market.removeFromWhishList( this.whishesPanel.getSelectedValue() ) ) );

		addToCart.addActionListener( event -> Ui.run( this,"Move to cart",() -> moveToCart( market,this.whishesPanel.getSelectedValue() ) ) );

		this.addAllToCart.addActionListener( event -> Ui.run( this,"Move all to cart",() -> {
			final List<String> problems = new ArrayList<>();
			for( final Product product : market.requireUser().getWishes() )
				try {
					moveToCart( market,product );
				}
				catch( IOException | RuntimeException ex ) {
					problems.add( product.getName() + ": " + Ui.describe( ex ) );
				}

			if( !problems.isEmpty() )
				throw new IOException( "Some wishes could not be moved:\n" + String.join( "\n",problems ) );
		} ) );

		pack();

		userUpdate( market,market.getUser() );
	}

	/**
	 * Adds the product to the cart, then takes it off the wish list. When the
	 * second step fails the product is in both, which is safe to retry.
	 */
	private static void moveToCart( final Market market,final Product product ) throws IOException {
		market.addToCart( product );
		market.removeFromWhishList( product );
	}

	@Override
	public void userUpdate( final Market market,final Optional<User> user ) {
		if( user.isEmpty() ) {
			setTitle( "Wish list" );
			this.whishesPanel.updateProducts( List.of() );
			this.addAllToCart.setEnabled( false );
			return;
		}

		setTitle( MessageFormat.format( "{0}''s wish list",user.get().getNickname() ) );

		this.whishesPanel.updateProducts( user.get().getWishes() );
		this.addAllToCart.setEnabled( !user.get().getWishes().isEmpty() );
	}
}
