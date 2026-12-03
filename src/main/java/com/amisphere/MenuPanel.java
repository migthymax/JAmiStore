package com.amisphere;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.IOException;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.event.ListSelectionListener;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.amisphere.market.Market;
import com.amisphere.market.Product;

public class MenuPanel extends JPanel {

	/**
	 * Auto generated serialUID
	 */
	private static final long serialVersionUID = -7411643295748249058L;

	/**
	 * {@link Logger} for logging proposes.
	 */
	@SuppressWarnings( "unused" )
	transient final static private Logger logger = LogManager.getLogger();

	final CategoriesPanel<Product> products;

	MenuPanel( final Market market ) throws IOException {

		setLayout( new BorderLayout() );
		setMinimumSize( new Dimension( 900,800 ) );

		this.products = new CategoriesPanel<>( market,market.getProducts().values(),Sort.forProducts(),new ProductCellRenderer() );
		add( BorderLayout.CENTER,this.products );

		final JButton addToWishes = new JButton( "Add to wish list" );
		addToWishes.setToolTipText( "Add to wish list (log in first)" );
		addToWishes.setHorizontalAlignment( SwingConstants.CENTER );
		addToWishes.setEnabled( false );

		final JButton addToCart = new JButton( "Add to cart" );
		addToCart.setToolTipText( "Add to cart (log in first)" );
		addToCart.setHorizontalAlignment( SwingConstants.CENTER );
		addToCart.setEnabled( false );

		final JPanel actions = new JPanel( new FlowLayout( SwingConstants.CENTER,5,0 ) );
		actions.setOpaque( false );
		actions.add( addToWishes );
		actions.add( addToCart );
		add( BorderLayout.SOUTH,actions );

		// The buttons need both a selected product and a logged in user.
		final Runnable updateButtons = () -> {
			final boolean enabled = this.products.getSelectedValue() != null && market.getUser().isPresent();
			addToWishes.setEnabled( enabled );
			addToCart.setEnabled( enabled );
		};
		this.products.addListSelectionListener( event -> updateButtons.run() );
		market.addUserUpdateListener( ( m,user ) -> updateButtons.run() );

		addToWishes.addActionListener( event -> Ui.run( this,"Add to wish list",() -> market.addToWhishList( getSelectedValue() ) ) );

		addToCart.addActionListener( event -> Ui.run( this,"Add to cart",() -> market.addToCart( getSelectedValue() ) ) );
	}

	public void addListSelectionListener( final ListSelectionListener listener ) {
		this.products.addListSelectionListener( listener );
	}

	public Product getSelectedValue() {
		return this.products.getSelectedValue();
	}
}
