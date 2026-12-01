package com.amisphere;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.io.IOException;
import java.text.DateFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.text.DefaultCaret;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.amisphere.market.Currency;
import com.amisphere.market.Market;
import com.amisphere.market.Market.UserUpdateListener;
import com.amisphere.market.Product;
import com.amisphere.market.User;

/**
 * The selected product: name, details and a prominent price at the top, then
 * the descriptions. It always opens scrolled to the top, and follows the
 * width of its scroll pane so the descriptions wrap.
 */
class ProductPanel extends JPanel implements UserUpdateListener,Scrollable {

	/**
	 * Auto generated serialUID
	 */
	private static final long serialVersionUID = -6459770403090185467L;

	/**
	 * {@link Logger} for logging proposes.
	 */
	transient final static private Logger logger = LogManager.getLogger();

	final private Market market;

	private Product product = null;

	ProductPanel( final Market market ) {
		this.market = market;
		this.market.addUserUpdateListener( this );

		setOpaque( false );
		setLayout( new GridBagLayout() );
	}

	public void setProduct( final Product product ) {
		removeAll();

		this.product = product;

		if( product != null ) {
			final GridBagConstraints constraints = new GridBagConstraints();
			constraints.gridx = 0;
			constraints.gridy = 0;
			constraints.weightx = 1;
			constraints.anchor = GridBagConstraints.FIRST_LINE_START;
			constraints.fill = GridBagConstraints.HORIZONTAL;
			constraints.insets = new Insets( 2,8,2,8 );

			final Font base = getFont();

			final JLabel name = new JLabel( product.getName() );
			name.setFont( base.deriveFont( Font.BOLD,base.getSize2D() + 6f ) );
			constraints.insets = new Insets( 8,8,2,8 );
			add( name,constraints );
			constraints.insets = new Insets( 2,8,2,8 );

			final List<String> details = new ArrayList<>();
			if( product.getVersion() != null && !product.getVersion().isBlank() )
				details.add( "Version " + product.getVersion() );
			product.getPublisher().ifPresent( publisher -> details.add( "by " + publisher.getName() ) );
			if( product.getCategory() != null )
				details.add( product.getCategory().getName() );
			if( !details.isEmpty() ) {
				constraints.gridy++;
				add( new JLabel( String.join( "  ·  ",details ) ),constraints );
			}

			// The price, large and on its own line.
			final JLabel price = new JLabel( price( product.getPrice() ) );
			price.setFont( base.deriveFont( Font.BOLD,base.getSize2D() * 2f ) );
			constraints.gridy++;
			constraints.insets = new Insets( 10,8,0,8 );
			add( price,constraints );
			constraints.insets = new Insets( 0,8,2,8 );

			final JLabel priceNote = new JLabel( product.getPrice() == 0 ? " " : priceNote() );
			priceNote.setFont( base.deriveFont( base.getSize2D() - 1f ) );
			constraints.gridy++;
			add( priceNote,constraints );
			constraints.insets = new Insets( 2,8,2,8 );

			if( product.getUpgradeFrom().isPresent() && product.getUpgradePrice().isPresent() ) {
				constraints.gridy++;
				add( new JLabel( "Upgrade from " + product.getUpgradeFrom().get().getName() + ": " + price( product.getUpgradePrice().getAsDouble() ) ),constraints );
			}

			product.getAvailable().ifPresent( date -> {
				constraints.gridy++;
				add( new JLabel( "Available from " + DateFormat.getDateInstance( DateFormat.MEDIUM ).format( date ) ),constraints );
			} );

			constraints.insets = new Insets( 8,5,5,5 );
			addSection( "Overview",product.getOverview(),constraints );
			addSection( "Features",product.getFeatures(),constraints );
			addSection( "Requirements",product.getRequirements(),constraints );

			// Takes up the spare height, so short content sits at the top.
			constraints.gridy++;
			constraints.weighty = 1;
			constraints.fill = GridBagConstraints.BOTH;
			add( new JLabel(),constraints );
		}

		revalidate();
		repaint();

		// Wrapped text only knows its height after a first layout, so lay out
		// once more, then show the top.
		SwingUtilities.invokeLater( () -> {
			revalidate();
			scrollRectToVisible( new Rectangle( 0,0,1,1 ) );
		} );
	}

	private void addSection( final String title,final String text,final GridBagConstraints constraints ) {
		if( text == null || text.isBlank() )
			return;

		final JTextArea area = new JTextArea( text ) {

			private static final long serialVersionUID = 1L;

			// Report no width of its own, so the layout gives it the panel's
			// width and the height follows from wrapping at that width.
			@Override
			public Dimension getPreferredSize() {
				return new Dimension( 1,super.getPreferredSize().height );
			}

			@Override
			public Dimension getMinimumSize() {
				return new Dimension( 1,super.getMinimumSize().height );
			}
		};
		area.setEditable( false );
		area.setLineWrap( true );
		area.setWrapStyleWord( true );
		area.setBorder( BorderFactory.createCompoundBorder( BorderFactory.createTitledBorder( title ),BorderFactory.createEmptyBorder( 2,4,4,4 ) ) );

		// A caret at the end of the text would scroll the panel down to it.
		area.setCaretPosition( 0 );
		if( area.getCaret() instanceof DefaultCaret )
			( (DefaultCaret)area.getCaret() ).setUpdatePolicy( DefaultCaret.NEVER_UPDATE );

		constraints.gridy++;
		add( area,constraints );
	}

	/**
	 * The price in the user's currency with VAT, or the catalogue price when
	 * nobody is logged in.
	 */
	private String price( final double amount ) {
		if( amount == 0 )
			return "Free";

		final NumberFormat format = NumberFormat.getNumberInstance();
		format.setMinimumFractionDigits( 2 );
		format.setMaximumFractionDigits( 2 );

		final Optional<User> user = this.market.getUser();
		if( user.isPresent() )
			return user.get().getCurrency().getSymbol() + " " + format.format( user.get().calcCurrency( amount ) );

		return baseCurrencySymbol().map( symbol -> symbol + " " ).orElse( "" ) + format.format( amount );
	}

	private String priceNote() {
		return this.market.getUser().isPresent() ? "including VAT, in your currency" : "excluding VAT - log in to see your price";
	}

	/**
	 * Catalogue prices are in the currency whose rate is 1.
	 */
	private Optional<String> baseCurrencySymbol() {
		try {
			return this.market.getCurrencies().values().stream().filter( currency -> currency.getRate() == 1.0 ).map( Currency::getSymbol ).findFirst();
		}
		catch( final IOException ioe ) {
			logger.debug( "Currencies not available: {}",ioe.getMessage() );
			return Optional.empty();
		}
	}

	@Override
	public void userUpdate( final Market market,final Optional<User> user ) {
		// Prices depend on the user's currency and country.
		if( this.product != null )
			setProduct( this.product );
	}

	@Override
	public Dimension getPreferredScrollableViewportSize() {
		return getPreferredSize();
	}

	@Override
	public int getScrollableUnitIncrement( final Rectangle visibleRect,final int orientation,final int direction ) {
		return 16;
	}

	@Override
	public int getScrollableBlockIncrement( final Rectangle visibleRect,final int orientation,final int direction ) {
		return orientation == SwingConstants.VERTICAL ? Math.max( 16,visibleRect.height - 32 ) : Math.max( 16,visibleRect.width - 32 );
	}

	@Override
	public boolean getScrollableTracksViewportWidth() {
		return true;
	}

	@Override
	public boolean getScrollableTracksViewportHeight() {
		// Fill the viewport when the content is shorter, so it starts at the top.
		return getParent() != null && getPreferredSize().height < getParent().getHeight();
	}
}
