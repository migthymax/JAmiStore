package com.amisphere;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsConfiguration;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.io.IOException;
import java.text.NumberFormat;
import java.util.Map;
import java.util.Optional;

import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.amisphere.market.Currency;
import com.amisphere.market.Market;
import com.amisphere.market.Market.UserUpdateListener;
import com.amisphere.market.User;

/**
 * The header: the user's portrait with a Log in / Log out button under it,
 * and, when logged in, links to the purchases, wish list, cart and credit.
 */
class UserPanel extends JPanel implements UserUpdateListener {

	/**
	 * Auto generated serialUID
	 */
	private static final long serialVersionUID = -8955530128024897665L;

	/**
	 * {@link Logger} for logging proposes.
	 */
	transient final static private Logger logger = LogManager.getLogger();

	/**
	 * Link colours, chosen to read well on the dark header.
	 */
	private static final Color	LINK		= new Color( 110,175,255 );
	private static final Color	LINK_HOVER	= new Color( 190,220,255 );

	final private Market market;

	final private PurchasesFrame	purchaseFrame;
	final private WishesFrame		wishesFrame;
	final private CartFrame			cartFrame;

	final JLabel	profile;
	final JButton	login;
	final JLabel	purchases;
	final JLabel	wishes;
	final JLabel	cart;
	final JLabel	credit;

	UserPanel( final Market market ) throws IOException {
		this.market = market;
		market.addUserUpdateListener( this );

		this.purchaseFrame = new PurchasesFrame( market );
		this.wishesFrame = new WishesFrame( market );
		this.cartFrame = new CartFrame( market );

		setOpaque( false );
		setLayout( new GridBagLayout() );

		final GridBagConstraints constraints = new GridBagConstraints();
		constraints.gridx = 0;
		constraints.gridy = 0;
		constraints.anchor = GridBagConstraints.CENTER;
		constraints.fill = GridBagConstraints.NONE;
		constraints.insets = new Insets( 5,5,2,5 );

		// Portrait, with the nickname under it once logged in.
		this.profile = new JLabel();
		this.profile.setVerticalTextPosition( SwingConstants.BOTTOM );
		this.profile.setHorizontalTextPosition( SwingConstants.CENTER );
		this.profile.setForeground( Color.WHITE );
		this.profile.setFont( getFont().deriveFont( Font.BOLD ) );
		add( this.profile,constraints );

		// Log in / Log out, sized for the longer text so it does not jump.
		this.login = new JButton( "Log out" );
		final Dimension buttonSize = this.login.getPreferredSize();
		this.login.setPreferredSize( buttonSize );
		this.login.setMinimumSize( buttonSize );
		this.login.setFocusable( false );
		this.login.addActionListener( event -> logInOrOut() );
		constraints.gridy++;
		constraints.insets = new Insets( 2,5,5,5 );
		add( this.login,constraints );

		// The links, bottom right.
		final JPanel status = new JPanel( new FlowLayout( FlowLayout.RIGHT,18,0 ) );
		status.setOpaque( false );

		this.purchases = link( "Show your purchases",event -> toggle( this.purchaseFrame,event ) );
		this.wishes = link( "Show your wish list",event -> toggle( this.wishesFrame,event ) );
		this.cart = link( "Show your cart",event -> toggle( this.cartFrame,event ) );
		this.credit = link( "Change the currency prices are shown in",event -> chooseCurrency() );

		status.add( this.purchases );
		status.add( this.wishes );
		status.add( this.cart );
		status.add( this.credit );

		constraints.gridx = 1;
		constraints.gridy = 0;
		constraints.gridheight = 2;
		constraints.weightx = 1;
		constraints.anchor = GridBagConstraints.LAST_LINE_END;
		constraints.insets = new Insets( 5,5,10,10 );
		add( status,constraints );

		userUpdate( market,market.getUser() );
	}

	/**
	 * A label that looks and behaves like a link: link colour, underlined,
	 * larger bold text, hand cursor, lighter while the mouse is over it.
	 */
	private static JLabel link( final String tooltip,final java.util.function.Consumer<MouseEvent> onClick ) {
		final JLabel label = new JLabel();
		final Font base = label.getFont();
		label.setFont( base.deriveFont( Font.BOLD,base.getSize2D() + 3f ).deriveFont( Map.of( TextAttribute.UNDERLINE,TextAttribute.UNDERLINE_ON ) ) );
		label.setForeground( LINK );
		label.setCursor( Cursor.getPredefinedCursor( Cursor.HAND_CURSOR ) );
		label.setToolTipText( tooltip );
		label.setVisible( false );
		label.addMouseListener( new MouseAdapter() {
			@Override
			public void mouseEntered( final MouseEvent event ) {
				label.setForeground( LINK_HOVER );
			}

			@Override
			public void mouseExited( final MouseEvent event ) {
				label.setForeground( LINK );
			}

			@Override
			public void mouseClicked( final MouseEvent event ) {
				onClick.accept( event );
			}
		} );
		return label;
	}

	private void logInOrOut() {
		if( this.market.getUser().isPresent() ) {
			this.market.logout();
			return;
		}

		final JPanel panel = new JPanel( new GridLayout( 0,1,2,2 ) );
		panel.add( new JLabel( "Username (as..):",SwingConstants.LEFT ) );
		final JTextField username = new JTextField();
		panel.add( username );
		panel.add( new JLabel( "Password:",SwingConstants.LEFT ) );
		final JPasswordField password = new JPasswordField();
		panel.add( password );

		if( JOptionPane.showConfirmDialog( this,panel,"Log in",JOptionPane.OK_CANCEL_OPTION ) == JOptionPane.OK_OPTION )
			Ui.run( this,"Log in",() -> this.market.login( username.getText().trim(),new String( password.getPassword() ) ) );
	}

	private void chooseCurrency() {
		Ui.run( this,"Change currency",() -> {
			final JComboBox<Currency> currencies = new JComboBox<>( this.market.getCurrencies().values().toArray( new Currency[ 0 ] ) );
			currencies.setRenderer( new CurrencyCellRenderer() );
			this.market.getUser().ifPresent( user -> currencies.setSelectedItem( user.getCurrency() ) );

			if( JOptionPane.showConfirmDialog( this,currencies,"Select desired currency",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE ) != JOptionPane.OK_OPTION )
				return;

			final Currency currency = (Currency)currencies.getSelectedItem();
			if( currency != null )
				this.market.updateCurrency( currency );
		} );
	}

	/**
	 * Hides the window, or shows it at the click, kept inside the screen.
	 */
	private static void toggle( final JFrame frame,final MouseEvent event ) {
		if( frame.isVisible() ) {
			frame.setVisible( false );
			return;
		}

		frame.setLocation( onScreen( frame,event.getLocationOnScreen(),event.getComponent().getGraphicsConfiguration() ) );
		frame.setVisible( true );
		frame.toFront();
	}

	/**
	 * The position nearest to {@code wanted} that keeps the window inside the
	 * usable area (without the taskbar) of the screen.
	 */
	static Point onScreen( final Window window,final Point wanted,final GraphicsConfiguration screen ) {
		if( screen == null )
			return wanted;

		final Rectangle bounds = screen.getBounds();
		final Insets taskbar = Toolkit.getDefaultToolkit().getScreenInsets( screen );
		final int left = bounds.x + taskbar.left,top = bounds.y + taskbar.top;
		final int right = bounds.x + bounds.width - taskbar.right,bottom = bounds.y + bounds.height - taskbar.bottom;

		final int x = Math.max( left,Math.min( wanted.x,right - window.getWidth() ) );
		final int y = Math.max( top,Math.min( wanted.y,bottom - window.getHeight() ) );
		return new Point( x,y );
	}

	/**
	 * The user's avatar, or the store's unknown avatar, or a blank one when
	 * neither can be loaded; never fails.
	 */
	private static ImageIcon avatar( final Market market,final Optional<User> user ) {
		try {
			return Ui.icon( user.isPresent() ? user.get().getAvatar() : market.getUnknownAvatar() );
		}
		catch( final IOException ioe ) {
			logger.warn( "Cannot load avatar: {}",ioe.getMessage() );
		}

		if( user.isPresent() )
			try {
				return Ui.icon( market.getUnknownAvatar() );
			}
			catch( final IOException ioe ) {
				logger.warn( "Cannot load unknown avatar: {}",ioe.getMessage() );
			}

		return Ui.icon( null );
	}

	@Override
	public void userUpdate( final Market market,final Optional<User> user ) {
		if( user.isEmpty() ) {
			this.purchaseFrame.setVisible( false );
			this.wishesFrame.setVisible( false );
			this.cartFrame.setVisible( false );
		}

		this.profile.setIcon( avatar( market,user ) );
		// A blank line while logged out keeps the header the same height.
		this.profile.setText( user.map( User::getNickname ).filter( name -> !name.isBlank() ).orElse( " " ) );

		this.login.setText( user.isPresent() ? "Log out" : "Log in" );
		this.login.setToolTipText( user.isPresent() ? "Log out of the store" : "Log in to the store" );

		this.purchases.setVisible( user.isPresent() );
		this.wishes.setVisible( user.isPresent() );
		this.cart.setVisible( user.isPresent() );
		this.credit.setVisible( user.isPresent() );

		user.ifPresent( u -> {
			this.purchases.setText( "Purchases: " + u.getPurchases().size() );
			this.wishes.setText( "Wishes: " + u.getWishes().size() );
			this.cart.setText( "Cart: " + u.getCart().size() );

			final NumberFormat format = NumberFormat.getNumberInstance();
			format.setMinimumFractionDigits( 2 );
			format.setMaximumFractionDigits( 2 );
			this.credit.setText( "Credit: " + u.getCurrency().getSymbol() + " " + format.format( u.calcCurrency( u.getCredits() ) ) );
		} );
	}
}
