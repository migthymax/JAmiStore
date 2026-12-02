package com.amisphere.market;

import java.awt.Desktop;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Comparator;
import java.util.EventListener;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.zip.CRC32;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;
import javax.swing.ListModel;
import javax.swing.event.EventListenerList;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import com.amisphere.xml.MalformedXMLInputStream;

public final class Market {

	/**
	 * {@link Logger} for logging proposes.
	 */
	transient final static private Logger logger = LogManager.getLogger();

	/**
	 * How long to wait for the server to accept a connection, in milliseconds.
	 */
	private static final int CONNECT_TIMEOUT = 15_000;

	/**
	 * How long a single read may stall before the request fails, in milliseconds.
	 */
	private static final int READ_TIMEOUT = 30_000;

	/**
	 * The store's download page, for files J'AmiStore cannot fetch itself
	 * (those the store links only through an encrypted address, such as
	 * Enhancer Software).
	 */
	public static final String DOWNLOAD_PAGE = "https://www.amisphere.com/download/";

	public static class Countries extends HashMap<Integer,Country> {

		/**
		 * Auto generated serialUID
		 */
		private static final long serialVersionUID = -5517373805803403446L;

		private Countries() {
		}
	}

	public static class Currencies extends HashMap<Integer,Currency> {

		/**
		 * Auto generated serialUID
		 */
		private static final long serialVersionUID = -5517373805803403446L;

		private Currencies() {
		}
	}

	public static class Categories extends HashMap<Integer,Category> {

		/**
		 * Auto generated serialUID
		 */
		private static final long serialVersionUID = -3317898194716507400L;

		private Categories() {
			put( -1,null );
		}

		static public Categories fromGoods( final Collection<? extends Good> goods ) {
			final Categories result = new Categories();

			for( final Good good : goods )
				add( result,good );

			return result;
		}

		static public Categories fromGoods( final ListModel<? extends Good> goods ) {
			final Categories result = new Categories();

			for( int index = 0;index < goods.getSize();index++ )
				add( result,goods.getElementAt( index ) );

			return result;
		}

		static private void add( final Categories result,final Good good ) {
			if( good == null )
				return;

			final Category category = good.getCategory();
			if( category != null )
				result.putIfAbsent( category.getId(),category );
		}
	}

	public static class Publishers extends HashMap<Integer,Publisher> {

		/**
		 * Auto generated serialUID
		 */
		private static final long serialVersionUID = 7137155948058571921L;

		private Publishers() {
		}
	}

	public static class Products extends HashMap<Integer,Product> {

		/**
		 * Auto generated serialUID
		 */
		private static final long serialVersionUID = 2153148719943817899L;

		private Products() {
		}
	}

	public class Purchases extends HashMap<Integer,Purchase> {

		/**
		 * Auto generated serialUID
		 */
		private static final long serialVersionUID = -8720683544620592692L;

		private Purchases() {
		}
	}

	public interface UserUpdateListener extends EventListener {

		public void userUpdate( Market market,Optional<User> user );
	}

	private final URL server;

	private final URL store_version;

	private final URL	function_countries;
	private final URL	function_currencies;
	private final URL	function_publishers;
	private final URL	function_categories;
	private final URL	function_product_categories;
	private final URL	function_product_info;

	private final URL	download_function_user;
	private final URL	download_function_profile;
	private final URL	download_function_mypurchases;
	private final URL	download_function_whishlist;
	private final URL	download_function_getcart;
	private final URL	download_function_addtocart;
	private final URL	download_function_removefromcart;
	private final URL	download_function_checkout;
	private final URL	download_function_buy;
	private final URL	download_function_filemanager;
	private final URL	download_function_pdforderhistory;

	private final URL images_avatars_showavatar;

	private final DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();

	private Optional<Countries>		countries	= Optional.empty();
	private Optional<Currencies>	currencies	= Optional.empty();

	private Optional<Categories>	categories	= Optional.empty();
	private Optional<Publishers>	publishers	= Optional.empty();
	private Optional<Products>		products	= Optional.empty();

	private Optional<BufferedImage> avatarUnknown = Optional.empty();

	// Read by downloads running on a background thread.
	private volatile Optional<User>	user		= Optional.empty();
	private Optional<Currency>	currency	= Optional.empty();

	private final EventListenerList listeners = new EventListenerList();

	public Market() {
		try {
			this.dbf.setFeature( XMLConstants.FEATURE_SECURE_PROCESSING,true );

			this.server = new URL( "https://www.amisphere.com" );

			this.store_version = new URL( this.server,"storeversion.txt" );

			this.function_countries = new URL( this.server,"functions/countries.php" );
			this.function_currencies = new URL( this.server,"functions/currencies.php" );
			this.function_publishers = new URL( this.server,"functions/publishers.php" );
			this.function_categories = new URL( this.server,"functions/categories.php" );
			this.function_product_categories = new URL( this.server,"functions/product_categories.php" );
			this.function_product_info = new URL( this.server,"functions/product_info.php" );

			this.download_function_user = new URL( this.server,"download/functions/user.php" );
			this.download_function_profile = new URL( this.server,"download/functions/getprofile.php" );
			this.download_function_mypurchases = new URL( this.server,"download/functions/mypurchases.php" );
			this.download_function_whishlist = new URL( this.server,"download/functions/wishlist.php" );
			this.download_function_getcart = new URL( this.server,"download/functions/getcart.php" );
			this.download_function_addtocart = new URL( this.server,"download/functions/addtocart.php" );
			this.download_function_removefromcart = new URL( this.server,"download/functions/removefromcart.php" );
			this.download_function_checkout = new URL( this.server,"checkout.php" );
			this.download_function_buy = new URL( this.server,"download/functions/buy.php" );
			this.download_function_filemanager = new URL( this.server,"download/functions/file_manager.php" );
			this.download_function_pdforderhistory = new URL( this.server,"download/functions/pdforderhistory.php" );

			this.images_avatars_showavatar = new URL( this.server,"images/avatars/showavatar.php" );
		}
		catch( final MalformedURLException | ParserConfigurationException ex ) {
			// Only reachable through a programming error in the constants above.
			throw new IllegalStateException( ex.getMessage(),ex );
		}

	}

	// ---------------------------------------------------------------------
	// Transport helpers
	// ---------------------------------------------------------------------

	/**
	 * Opens a connection with timeouts set, and the login sent when given.
	 */
	private static URLConnection open( final URL url,final String authToken ) throws IOException {
		final URLConnection connection = url.openConnection();
		connection.setConnectTimeout( CONNECT_TIMEOUT );
		connection.setReadTimeout( READ_TIMEOUT );
		if( authToken != null )
			connection.setRequestProperty( "Authorization","Basic " + authToken );
		return connection;
	}

	private static URL withQuery( final URL base,final String query ) throws MalformedURLException {
		return new URL( base.toExternalForm() + query );
	}

	private static String encode( final Object value ) {
		return URLEncoder.encode( String.valueOf( value ),StandardCharsets.UTF_8 );
	}

	private Document fetchXml( final URL url,final String authToken ) throws IOException {
		return fetchXml( url,authToken,false );
	}

	/**
	 * Fetches and parses one XML answer. The connection is always closed, and
	 * an unreadable answer is reported as a {@link MarketDataException}.
	 */
	private Document fetchXml( final URL url,final String authToken,final boolean decodeAsUtf8 ) throws IOException {
		final URLConnection connection = open( url,authToken );
		try( InputStream response = new MalformedXMLInputStream( connection.getInputStream() ) ) {
			// The factory is not thread-safe, and downloads run off the event thread.
			final DocumentBuilder db;
			synchronized( this.dbf ) {
				db = this.dbf.newDocumentBuilder();
			}

			final Document doc = decodeAsUtf8 ? db.parse( new InputSource( new InputStreamReader( response,StandardCharsets.UTF_8 ) ) ) : db.parse( response );
			if( doc.getDocumentElement() == null )
				throw new MarketDataException( "The server sent an empty answer for " + url.getPath() );
			doc.getDocumentElement().normalize();

			return doc;
		}
		catch( ParserConfigurationException | SAXException ex ) {
			throw new MarketDataException( "The server sent an unreadable answer for " + url.getPath() + ": " + ex.getMessage(),ex );
		}
	}

	/**
	 * Fetches the first line of a plain text answer, trimmed; empty when the
	 * answer has no body.
	 */
	private static Optional<String> fetchLine( final URL url,final String authToken ) throws IOException {
		final URLConnection connection = open( url,authToken );
		try( BufferedReader response = new BufferedReader( new InputStreamReader( connection.getInputStream(),StandardCharsets.UTF_8 ) ) ) {
			final String line = response.readLine();
			return line == null ? Optional.empty() : Optional.of( line.trim() );
		}
	}

	// ---------------------------------------------------------------------
	// XML helpers: a missing element never becomes a NullPointerException
	// ---------------------------------------------------------------------

	private static Optional<String> first( final NodeList nodes ) {
		if( nodes == null || nodes.getLength() == 0 || nodes.item( 0 ) == null )
			return Optional.empty();

		final String content = nodes.item( 0 ).getTextContent();
		return content == null ? Optional.empty() : Optional.of( content.trim() );
	}

	static Optional<String> text( final Element parent,final String tag ) {
		return first( parent.getElementsByTagName( tag ) );
	}

	static Optional<String> text( final Document doc,final String tag ) {
		return first( doc.getElementsByTagName( tag ) );
	}

	/**
	 * Text of the first {@code tag} below {@code parent}, or "" when missing.
	 */
	static String optional( final Element parent,final String tag ) {
		return text( parent,tag ).orElse( "" );
	}

	static String optional( final Document doc,final String tag ) {
		return text( doc,tag ).orElse( "" );
	}

	static String required( final Element parent,final String tag ) throws MarketDataException {
		final String value = optional( parent,tag );
		if( value.isEmpty() )
			throw new MarketDataException( "missing <" + tag + "> in <" + parent.getTagName() + ">" );
		return value;
	}

	static String required( final Document doc,final String tag ) throws MarketDataException {
		final String value = optional( doc,tag );
		if( value.isEmpty() )
			throw new MarketDataException( "missing <" + tag + ">" );
		return value;
	}

	static String requiredAttribute( final Element element,final String name ) throws MarketDataException {
		final String value = element.getAttribute( name ).trim();
		if( value.isEmpty() )
			throw new MarketDataException( "missing attribute '" + name + "' on <" + element.getTagName() + ">" );
		return value;
	}

	static int parseId( final String value,final String what ) throws MarketDataException {
		try {
			return Integer.parseInt( value.trim() );
		}
		catch( final NumberFormatException nfe ) {
			throw new MarketDataException( "bad " + what + " '" + value + "'",nfe );
		}
	}

	static List<Element> elements( final Document doc,final String tag ) {
		final List<Element> result = new ArrayList<>();

		final NodeList nodes = doc.getElementsByTagName( tag );
		for( int index = 0;index < nodes.getLength();index++ ) {
			final Node node = nodes.item( index );
			if( node != null && node.getNodeType() == Node.ELEMENT_NODE )
				result.add( (Element)node );
		}

		return result;
	}

	private static void skip( final String kind,final Element element,final Exception ex ) {
		logger.warn( "Skipping {} '{}' sent by the server: {}",kind,element.getAttribute( "id" ),ex.getMessage() );
	}

	// ---------------------------------------------------------------------
	// Catalogue
	// ---------------------------------------------------------------------

	public String getStoreVersion() throws IOException {
		return fetchLine( this.store_version,null ).filter( version -> !version.isEmpty() ).orElse( "unknown" );
	}

	public BufferedImage getUnknownAvatar() throws IOException {
		if( this.avatarUnknown.isEmpty() )
			this.avatarUnknown = Optional.of( retrieveUnknownAvatar() );

		return this.avatarUnknown.get();
	}

	public BufferedImage retrieveUnknownAvatar() throws IOException {
		return readImage( this.images_avatars_showavatar );
	}

	BufferedImage getAvatar( final User user ) throws IOException {
		return readImage( withQuery( this.images_avatars_showavatar,"?username=" + encode( user.getId() + ".jpg" ) ) );
	}

	private static BufferedImage readImage( final URL url ) throws IOException {
		try( InputStream in = open( url,null ).getInputStream() ) {
			final BufferedImage image = ImageIO.read( in );
			if( image == null )
				throw new MarketDataException( "The server did not send a readable image for " + url.getPath() );
			return image;
		}
	}

	public Currencies getCurrencies() throws IOException {
		if( this.currencies.isEmpty() )
			this.currencies = Optional.of( retrieveCurrencies() );

		return this.currencies.get();
	}

	private Currencies retrieveCurrencies() throws IOException {
		final Currencies result = new Currencies();

		for( final Element currency : elements( fetchXml( this.function_currencies,null ),"currency" ) )
			try {
				final Currency.Builder builder = new Currency.Builder();
				builder.setId( requiredAttribute( currency,"id" ) );
				builder.setName( required( currency,"name" ) );
				builder.setSymbol( optional( currency,"symbol" ) );
				builder.setRate( required( currency,"rate" ) );

				result.put( builder.getId(),builder.build() );
			}
			catch( MarketDataException | IllegalArgumentException ex ) {
				skip( "currency",currency,ex );
			}

		return result;
	}

	public Countries getCountries() throws IOException {
		if( this.countries.isEmpty() )
			this.countries = Optional.of( retrieveCountries() );

		return this.countries.get();
	}

	private Countries retrieveCountries() throws IOException {
		final Countries result = new Countries();

		for( final Element country : elements( fetchXml( this.function_countries,null ),"country" ) )
			try {
				final Country.Builder builder = new Country.Builder();
				builder.setId( requiredAttribute( country,"id" ) );
				builder.setName( required( country,"name" ) );
				builder.setVatRate( required( country,"vatrate" ) );

				result.put( builder.getId(),builder.build() );
			}
			catch( MarketDataException | IllegalArgumentException ex ) {
				skip( "country",country,ex );
			}

		return result;
	}

	public Categories getCategories() throws IOException {
		if( this.categories.isEmpty() )
			this.categories = Optional.of( retrieveCategories() );

		return this.categories.get();
	}

	private Categories retrieveCategories() throws IOException {
		final Categories result = new Categories();

		final Map<Integer,Category.Builder> builders = new LinkedHashMap<>();

		for( final Element category : elements( fetchXml( this.function_categories,null ),"category" ) )
			try {
				final Category.Builder builder = new Category.Builder();
				builder.setId( requiredAttribute( category,"id" ) );
				builder.setName( category.getTextContent() == null ? "" : category.getTextContent() );

				builders.put( builder.getId(),builder );
			}
			catch( MarketDataException | IllegalArgumentException ex ) {
				skip( "category",category,ex );
			}

		for( final Element category : elements( fetchXml( this.function_product_categories,null ),"category" ) )
			try {
				final int id = parseId( requiredAttribute( category,"id" ),"category id" );
				final String name = optional( category,"name" );

				Category.Builder builder = builders.get( id );
				if( builder == null ) {
					logger.warn( "Category {} '{}' has products but is not in the category list",id,name );
					builder = new Category.Builder().setId( id ).setName( name.isEmpty() ? "Category " + id : name );
					builders.put( id,builder );
				}
				else if( !name.isEmpty() && !name.equals( builder.getName() ) )
					logger.warn( "Category name '{}' differs compared to '{}'",builder.getName(),name );

				final String count = optional( category,"productcount" );
				builder.setProductCount( count.isEmpty() ? "0" : count );
			}
			catch( MarketDataException | IllegalArgumentException ex ) {
				skip( "product category",category,ex );
			}

		for( final Category.Builder builder : builders.values() )
			result.put( builder.getId(),builder.build() );

		return result;
	}

	public Publishers getPublishers() throws IOException {
		if( this.publishers.isEmpty() )
			this.publishers = Optional.of( retrievePublishers() );

		return this.publishers.get();
	}

	private Publishers retrievePublishers() throws IOException {
		final Publishers result = new Publishers();

		for( final Element publisher : elements( fetchXml( this.function_publishers,null ),"publisher" ) )
			try {
				final Publisher.Builder builder = new Publisher.Builder();
				builder.setId( requiredAttribute( publisher,"id" ) );
				builder.setName( required( publisher,"name" ) );

				final NodeList images = publisher.getElementsByTagName( "image" );
				if( images.getLength() > 0 && images.item( 0 ) instanceof Element ) {
					final String size = ( (Element)images.item( 0 ) ).getAttribute( "size" ).trim();
					try {
						if( !size.isEmpty() && Integer.parseInt( size ) > 0 )
							logger.debug( "Publisher {} has an image; images are not retrieved yet",builder.getName() );
					}
					catch( final NumberFormatException nfe ) {
						logger.debug( "Publisher {} has an image with a bad size '{}'",builder.getName(),size );
					}
				}

				result.put( builder.getId(),builder.build() );
			}
			catch( MarketDataException | IllegalArgumentException ex ) {
				skip( "publisher",publisher,ex );
			}

		return result;
	}

	public Products getProducts() throws IOException {
		if( this.products.isEmpty() )
			this.products = Optional.of( retrieveProducts( getCategories(),getPublishers() ) );

		return this.products.get();
	}

	private Products retrieveProducts( final Categories categories,final Publishers publishers ) throws IOException {
		final Products result = new Products();

		final Document doc = fetchXml( withQuery( this.function_product_info,"?id=all&version=1.1" ),null,true );

		// Categories a product names that the category list did not have.
		final Map<Integer,Category> unknownCategories = new HashMap<>();

		// Every parsed product, with the reference to the product it upgrades from.
		final Map<Product.Builder,String> pending = new LinkedHashMap<>();

		for( final Element product : elements( doc,"product" ) )
			try {
				final Product.Builder builder = new Product.Builder();
				builder.setId( requiredAttribute( product,"id" ) );
				builder.setCode( required( product,"code" ) );

				final int categoryId = parseId( required( product,"category" ),"category" );
				Category category = categories.get( categoryId );
				if( category == null )
					category = unknownCategories.computeIfAbsent( categoryId,id -> {
						logger.warn( "Products use category {}, which is not in the category list",id );
						return new Category.Builder().setId( id ).setName( "Category " + id ).build();
					} );
				builder.setCategory( category );

				builder.setPublisher( publishers,optional( product,"publisher" ) );
				builder.setName( required( product,"name" ) );
				builder.setVersion( optional( product,"version" ) );
				builder.setStatus( optional( product,"status" ) );
				builder.setPrice( required( product,"price" ) );
				try {
					builder.setAvailable( optional( product,"available" ) );
				}
				catch( final ParseException pe ) {
					logger.debug( "Product {} has an unreadable availability date: {}",builder.getId(),pe.getMessage() );
				}
				builder.setUpgradePrice( optional( product,"upgradeprice" ) );
				builder.setOverview( optional( product,"overview" ) );
				builder.setFeatures( optional( product,"features" ) );
				builder.setRequirements( optional( product,"requirements" ) );
				builder.setBrochure( optional( product,"brochure" ) );

				pending.put( builder,optional( product,"upgradefromproduct" ) );
			}
			catch( MarketDataException | IllegalArgumentException ex ) {
				skip( "product",product,ex );
			}

		// A product can only be built once the product it upgrades from is
		// built, so build in rounds until a round makes no progress.
		boolean progress = true;
		while( !pending.isEmpty() && progress ) {
			progress = false;

			for( final Iterator<Map.Entry<Product.Builder,String>> it = pending.entrySet().iterator();it.hasNext(); ) {
				final Map.Entry<Product.Builder,String> entry = it.next();
				try {
					entry.getKey().setUpgradeFrom( result,entry.getValue() );
				}
				catch( final NoSuchElementException nsee ) {
					continue;
				}

				result.put( entry.getKey().getId(),entry.getKey().build() );
				it.remove();
				progress = true;
			}
		}

		for( final Map.Entry<Product.Builder,String> entry : pending.entrySet() ) {
			logger.warn( "Upgrade product '{}' of product {} not in catalog!",entry.getValue(),entry.getKey().getId() );

			entry.getKey().setUpgradeFrom( (Product)null );
			result.put( entry.getKey().getId(),entry.getKey().build() );
		}

		return result;
	}

	// ---------------------------------------------------------------------
	// Wish list
	// ---------------------------------------------------------------------

	private Set<Product> getWishlist( final Products products,final String authToken ) throws IOException {
		final Set<Product> wishlist = new HashSet<>();

		final Document doc = fetchXml( withQuery( this.download_function_whishlist,"?product=all" ),authToken );

		final String content = doc.getDocumentElement().getTextContent();
		for( final String pid : ( content == null ? "" : content ).trim().split( "\\s+" ) ) {
			if( pid.isBlank() )
				continue;

			try {
				final Product product = products.get( Integer.parseInt( pid.trim() ) );
				if( product == null )
					logger.warn( "Wish list names product {}, which is not in the catalog",pid );
				else
					wishlist.add( product );
			}
			catch( final NumberFormatException nfe ) {
				logger.warn( "Wish list has an unreadable product id '{}'",pid );
			}
		}

		return wishlist;
	}

	public User addToWhishList( final Product product ) throws IllegalStateException,IOException {
		final User user = requireUser();
		requireSelection( product );

		if( !addWish( user,product ) )
			throw new IllegalStateException( "The server did not add " + product.getName() + " to your wish list." );

		return refresh( user );
	}

	private boolean addWish( final User user,final Product product ) throws IOException {
		return fetchLine( withQuery( this.download_function_whishlist,"?add=true&product=" + product.getId() ),user.getAuthToken() ).map( "added"::equalsIgnoreCase ).orElse( false );
	}

	public User removeFromWhishList( final Product product ) throws IllegalStateException,IOException {
		final User user = requireUser();
		requireSelection( product );

		if( !removeWish( user,product ) )
			throw new IllegalStateException( "The server did not remove " + product.getName() + " from your wish list." );

		return refresh( user );
	}

	private boolean removeWish( final User user,final Product product ) throws IOException {
		return fetchLine( withQuery( this.download_function_whishlist,"?remove=true&product=" + product.getId() ),user.getAuthToken() ).map( "removed"::equalsIgnoreCase ).orElse( false );
	}

	// ---------------------------------------------------------------------
	// Cart
	// ---------------------------------------------------------------------

	private Set<CartEntry> getCart( final Products products,final String authToken ) throws IOException {
		final Set<CartEntry> cart = new HashSet<>();

		for( final Element entry : elements( fetchXml( this.download_function_getcart,authToken ),"product" ) )
			try {
				final CartEntry.Builder builder = new CartEntry.Builder();
				builder.setId( required( entry,"cartid" ) );

				final String pid = entry.getAttribute( "id" ).trim();
				try {
					if( !pid.isEmpty() )
						builder.setProduct( products.get( Integer.parseInt( pid ) ) );
				}
				catch( final NumberFormatException nfe ) {
					logger.debug( "Cart entry {} has an unreadable product id '{}'",builder.getId(),pid );
				}
				if( builder.getProduct().isEmpty() )
					logger.warn( "Cart entry {} refers to product '{}', which is not in the catalog",builder.getId(),pid );

				builder.setPrice( optional( entry,"price" ) );
				builder.setGiftUsername( optional( entry,"giftusername" ) );
				builder.setGiftNickname( optional( entry,"giftnickname" ) );
				builder.setGiftMessage( optional( entry,"giftmessage" ) );

				cart.add( builder.build() );
			}
			catch( MarketDataException | IllegalArgumentException ex ) {
				skip( "cart entry",entry,ex );
			}

		return cart;
	}

	public User addToCart( final Product product ) throws IllegalStateException,IOException {
		final User user = requireUser();
		requireSelection( product );

		if( !addToCart( user,product ) )
			throw new IllegalStateException( "The server did not add " + product.getName() + " to your cart." );

		return refresh( user );
	}

	private boolean addToCart( final User user,final Product product ) throws IOException {
		final Document doc = fetchXml( withQuery( this.download_function_addtocart,"?product_id=" + product.getId() ),user.getAuthToken() );

		final String username = optional( doc.getDocumentElement(),"username" );
		final String productid = optional( doc,"product" );

		final boolean confirmed = Objects.equals( user.getId(),username ) && sameId( product.getId(),productid );
		if( !confirmed )
			logger.warn( "addtocart answered user '{}' product '{}' for product {}",username,productid,product.getId() );
		return confirmed;
	}

	public User removeFromCart( final CartEntry entry ) throws IllegalStateException,IOException {
		final User user = requireUser();
		requireSelection( entry );

		if( !removeFromCart( user,entry ) )
			throw new IllegalStateException( "The server did not remove " + entry.getName() + " from your cart." );

		return refresh( user );
	}

	private boolean removeFromCart( final User user,final CartEntry entry ) throws IOException {
		final Document doc = fetchXml( withQuery( this.download_function_removefromcart,"?cartid=" + entry.getId() ),user.getAuthToken() );

		final String username = optional( doc.getDocumentElement(),"username" );
		final String productid = optional( doc,"product" );

		// The product check is skipped when either side has no product.
		final boolean productMatches = entry.getProduct().isEmpty() || productid.isEmpty() || sameId( entry.getProduct().get().getId(),productid );

		final boolean confirmed = Objects.equals( user.getId(),username ) && productMatches;
		if( !confirmed )
			logger.warn( "removefromcart answered user '{}' product '{}' for cart entry {}",username,productid,entry.getId() );
		return confirmed;
	}

	private static boolean sameId( final int id,final String value ) {
		try {
			return id == Integer.parseInt( value.trim() );
		}
		catch( final NumberFormatException nfe ) {
			return false;
		}
	}

	/**
	 * Opens the store's checkout page, where the balance can be topped up.
	 */
	public void checkoutCart() throws IOException {
		final User user = requireUser();

		final URL checkout = withQuery( this.download_function_checkout,"?uid=" + encode( user.getId() ) + "&currency=" + encode( user.getCurrency().getName() ) + "&vat=" + user.getCountry().getVatRate() );
		try {
			browse( checkout.toURI() );
		}
		catch( final URISyntaxException use ) {
			throw new IOException( "Cannot build the checkout address: " + use.getMessage(),use );
		}
	}

	private static void browse( final URI uri ) throws IOException {
		if( !Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported( Desktop.Action.BROWSE ) )
			throw new IOException( "Cannot open a web browser on this system. Open this address yourself:\n" + uri );

		Desktop.getDesktop().browse( uri );
	}

	/**
	 * Buys every entry in the cart. An entry leaves the cart only once the
	 * server's purchase list shows it as newly bought; any entry that cannot
	 * be confirmed stays in the cart and is reported in the exception.
	 *
	 * @return the refreshed user
	 * @throws IOException when the purchase list could not be read, or when at
	 *         least one entry was not confirmed as bought
	 */
	public User buyCart() throws IOException {
		final User user = requireUser();

		final Set<Integer> ownedBefore = getPurchases( getProducts(),user.getAuthToken() ).keySet();

		final List<String> problems = new ArrayList<>();
		final List<CartEntry> attempted = new ArrayList<>();

		for( final CartEntry entry : user.getCart() ) {
			if( entry.getProduct().isEmpty() ) {
				problems.add( entry.getName() + ": this product is no longer in the catalogue" );
				continue;
			}

			try {
				buy( user,entry );
				attempted.add( entry );
			}
			catch( final IOException ioe ) {
				logger.warn( "Buying {} failed",entry.getName(),ioe );
				problems.add( entry.getName() + ": " + ioe.getMessage() );
			}
		}

		if( !attempted.isEmpty() ) {
			final Set<Integer> ownedAfter = getPurchases( getProducts(),user.getAuthToken() ).keySet();

			for( final CartEntry entry : attempted ) {
				final int id = entry.getProduct().get().getId();

				if( ownedAfter.contains( id ) && !ownedBefore.contains( id ) )
					try {
						if( !removeFromCart( user,entry ) )
							logger.warn( "Bought {}, but the server did not confirm removing it from the cart",entry.getName() );
					}
					catch( final IOException ioe ) {
						logger.warn( "Bought {}, but removing it from the cart failed",entry.getName(),ioe );
					}
				else
					problems.add( entry.getName() + ": the server did not confirm the purchase, so it was left in the cart. Check your purchases before trying again." );
			}
		}

		User refreshed = user;
		try {
			refreshed = refresh( user );
		}
		catch( final IOException ioe ) {
			problems.add( "Your account could not be reloaded afterwards: " + ioe.getMessage() );
		}

		if( !problems.isEmpty() )
			throw new IOException( "Not everything in the cart was bought:\n" + String.join( "\n",problems ) );

		return refreshed;
	}

	private void buy( final User user,final CartEntry entry ) throws IOException {
		final URLConnection connection = open( withQuery( this.download_function_buy,"?product=" + encode( entry.getProduct().get().getCode() ) ),user.getAuthToken() );

		try( InputStream response = connection.getInputStream() ) {
			final String answer = new String( response.readAllBytes(),StandardCharsets.UTF_8 ).trim();
			logger.debug( "buy {} answered: {}",entry.getProduct().get().getCode(),answer );
		}
	}

	// ---------------------------------------------------------------------
	// Purchases
	// ---------------------------------------------------------------------

	private Purchases getPurchases( final Products products,final String authToken ) throws IOException {
		final Purchases myPurchases = new Purchases();

		final Map<Integer,Purchase.Builder> builders = new LinkedHashMap<>();

		final Document doc = fetchXml( this.download_function_mypurchases,authToken );

		for( final Element purchase : elements( doc,"purchase" ) ) {
			final String pid = purchase.getTextContent() == null ? "" : purchase.getTextContent().trim();
			try {
				final Product product = products.get( Integer.parseInt( pid ) );
				if( product == null )
					logger.warn( "Purchase of product {}, which is not in the catalog, is not shown",pid );
				else
					builders.put( product.getId(),new Purchase.Builder().setPurchase( product ) );
			}
			catch( final NumberFormatException nfe ) {
				logger.warn( "Purchase list has an unreadable product id '{}'",pid );
			}
		}

		for( final Element purchased : elements( doc,"purchased" ) ) {
			final Purchase.Builder builder = builderFor( builders,purchased );
			if( builder != null )
				try {
					builder.setPurchased( purchased.getTextContent() );
				}
				catch( final ParseException pe ) {
					logger.warn( "Purchase of product {} has an unreadable date '{}'",purchased.getAttribute( "pid" ),purchased.getTextContent() );
				}
		}

		for( final Element version : elements( doc,"version" ) ) {
			final Purchase.Builder builder = builderFor( builders,version );
			if( builder != null )
				builder.setVersion( version.getTextContent() );
		}

		for( final Element keycode : elements( doc,"keycode" ) ) {
			final Purchase.Builder builder = builderFor( builders,keycode );
			if( builder != null )
				builder.setSerialCode( keycode.getTextContent() );
		}

		for( final Map.Entry<Integer,Purchase.Builder> entry : builders.entrySet() )
			myPurchases.put( entry.getKey(),entry.getValue().build() );

		return myPurchases;
	}

	private static Purchase.Builder builderFor( final Map<Integer,Purchase.Builder> builders,final Element element ) {
		final String pid = element.getAttribute( "pid" ).trim();
		try {
			final Purchase.Builder builder = builders.get( Integer.parseInt( pid ) );
			if( builder == null )
				logger.debug( "<{}> for product {}, which is not in the purchase list",element.getTagName(),pid );
			return builder;
		}
		catch( final NumberFormatException nfe ) {
			logger.debug( "<{}> has an unreadable pid '{}'",element.getTagName(),pid );
			return null;
		}
	}

	/**
	 * A file the store offers for a purchase. Large files are listed by the
	 * store as numbered parts ("zTools.lha.00", ".01", ...), which are
	 * consecutive slices of one file; they are fetched in order into it.
	 *
	 * @param fileName the name to show and save it under: the server's name
	 *        reduced to its last path element, so it cannot point anywhere
	 *        else, and without the store's numeric suffix ("zTools.lha.00"
	 *        becomes "zTools.lha")
	 * @param parts the pieces in order; one for an unsplit file
	 */
	public record Download( String fileName,List<Part> parts ) {

		/**
		 * @param serverName the name exactly as the store lists it
		 * @param url where to fetch it from
		 * @param size the size the store lists, or -1
		 * @param crc32 the CRC32 the store lists, or -1
		 * @param encryptedLink the store also gave an encrypted link, which
		 *        cannot be decoded, so {@code url} is the plain file request
		 *        tried in its place
		 */
		public record Part( String serverName,URL url,long size,long crc32,boolean encryptedLink ) {
		}

		public boolean isSplit() {
			return this.parts.size() > 1;
		}
	}

	/**
	 * The store lists files with a numeric suffix after the real extension,
	 * e.g. "zTools.lha.00"; group 1 is the name without it.
	 */
	private static final Pattern STORE_SUFFIX = Pattern.compile( "(.+\\.[A-Za-z0-9]+)\\.\\d+" );

	/**
	 * Told about a transfer's progress; may stop it.
	 */
	@FunctionalInterface
	public interface TransferListener {

		/**
		 * @param done bytes received so far
		 * @param total the size, or -1 when the server did not say
		 * @return false to cancel the transfer
		 */
		boolean transferred( long done,long total );

		/**
		 * Called before each part of a split file is fetched; the following
		 * {@link #transferred} calls count that part only.
		 *
		 * @param index the part, from 0
		 * @param count how many parts there are
		 */
		default void part( final int index,final int count ) {
		}
	}

	/**
	 * Asks the store which files it offers for the purchase, in the store's
	 * order. Makes a network request, so call it off the event thread.
	 *
	 * @return at least one file
	 */
	public List<Download> findDownloads( final Purchase purchase ) throws IOException {
		final User user = requireUser();
		requireSelection( purchase );

		final String code = purchase.getProduct().getCode();
		final Document doc = fetchXml( withQuery( this.download_function_filemanager,"?product=" + encode( code ) ),user.getAuthToken() );

		// Parts of the same file, by the name it is saved under, in the
		// store's order of first appearance; each part with its number, or -1.
		final Map<String,List<Map.Entry<Integer,Download.Part>>> files = new LinkedHashMap<>();
		for( final Element file : elements( doc,"file" ) ) {
			final String filename = optional( file,"name" );
			if( filename.isEmpty() )
				continue;

			// Some files come with an encrypted <url> (hex, AES-sized blocks)
			// that needs a key only the native client has. The plain file
			// request is tried instead; size and CRC32 show whether it worked.
			final boolean encrypted = text( file,"url" ).filter( url -> !url.isEmpty() ).isPresent();
			if( encrypted )
				logger.info( "File '{}' of {} has an encrypted link; trying the plain file request",filename,code );

			final String saveAs = safeFileName( filename );
			final Matcher suffix = STORE_SUFFIX.matcher( saveAs );
			final Download.Part part = new Download.Part( filename,withQuery( this.download_function_filemanager,"?product=" + encode( code ) + "&downloadfile=" + encode( filename ) ),// CRLF
					number( optional( file,"size" ) ),number( optional( file,"crc32" ) ),encrypted );

			if( suffix.matches() )
				files.computeIfAbsent( suffix.group( 1 ),name -> new ArrayList<>() ).add( Map.entry( Integer.parseInt( saveAs.substring( suffix.group( 1 ).length() + 1 ) ),part ) );
			else
				// An unnumbered file stands alone, even beside a numbered one.
				files.computeIfAbsent( saveAs,name -> new ArrayList<>() ).add( Map.entry( -1,part ) );
		}

		final List<Download> result = new ArrayList<>();
		for( final Map.Entry<String,List<Map.Entry<Integer,Download.Part>>> file : files.entrySet() ) {
			final List<Map.Entry<Integer,Download.Part>> parts = new ArrayList<>( file.getValue() );
			parts.sort( Map.Entry.comparingByKey() );

			// Joining with a part missing or twice would give a broken file.
			for( int index = 1;index < parts.size();index++ )
				if( parts.get( index ).getKey() != parts.get( index - 1 ).getKey() + 1 )
					throw new MarketDataException( "The store lists the parts of " + file.getKey() + " with a gap or a repeat (" + parts.stream().map( entry -> entry.getValue().serverName() ).toList() + "), so they cannot be joined." );

			result.add( new Download( file.getKey(),parts.stream().map( Map.Entry::getValue ).toList() ) );
		}

		logger.info( "{} offers {}",code,result );
		if( !result.isEmpty() )
			return result;

		throw new IOException( "The server listed no file to download for " + purchase.getName() + "." );
	}

	/**
	 * A non-negative whole number from the store, or -1 when missing or not
	 * a number.
	 */
	private static long number( final String value ) {
		try {
			final long parsed = Long.parseLong( value.trim() );
			return parsed >= 0 ? parsed : -1;
		}
		catch( final NumberFormatException nfe ) {
			return -1;
		}
	}

	/**
	 * The last path element of a server supplied file name.
	 */
	private static String safeFileName( final String filename ) throws MarketDataException {
		try {
			final Path name = Paths.get( filename.replace( '\\','/' ) ).getFileName();
			if( name == null || name.toString().isBlank() || ".".equals( name.toString() ) || "..".equals( name.toString() ) )
				throw new MarketDataException( "The server sent an unusable file name '" + filename + "'" );

			return name.toString();
		}
		catch( final InvalidPathException ipe ) {
			throw new MarketDataException( "The server sent an unusable file name '" + filename + "'",ipe );
		}
	}

	/**
	 * Fetches a purchase's file to {@code target}, reporting progress; the
	 * parts of a split file are appended in order. The data goes to
	 * "target.part" first and is renamed only when complete, so a failed or
	 * cancelled download never leaves a partial file under the real name.
	 * Call it off the event thread.
	 *
	 * @throws InterruptedIOException when the listener cancelled
	 */
	public void download( final Download download,final Path target,final TransferListener listener ) throws IOException {
		final String authToken = requireUser().getAuthToken();
		final Path part = target.resolveSibling( target.getFileName() + ".part" );

		try {
			try( OutputStream out = Files.newOutputStream( part ) ) {
				final List<Download.Part> parts = download.parts();
				for( int index = 0;index < parts.size();index++ ) {
					final Download.Part piece = parts.get( index );
					listener.part( index,parts.size() );
					try {
						verify( piece,transfer( piece.url(),authToken,out,listener ) );
					}
					catch( final InterruptedIOException cancelled ) {
						throw cancelled;
					}
					catch( final IOException ex ) {
						if( !piece.encryptedLink() )
							throw ex;
						// The plain request was only a fallback for an encrypted
						// link; point the user to the store's own download page,
						// which serves these files to a logged-in browser.
						throw new IOException( "The store only links " + download.fileName() + " through an encrypted address that J'AmiStore cannot decode, and fetching it directly did not work (" + ex.getMessage() + ").\nYou can download it in a web browser instead, from " + DOWNLOAD_PAGE,ex );
					}
				}
			}

			Files.move( part,target,StandardCopyOption.REPLACE_EXISTING );
		}
		catch( IOException | RuntimeException ex ) {
			Files.deleteIfExists( part );
			throw ex;
		}
	}

	/**
	 * Fetches the order history PDF to a temporary file, reporting progress.
	 * Call it off the event thread.
	 *
	 * @return the PDF file
	 */
	public Path downloadPurchaseHistory( final TransferListener listener ) throws IOException {
		final User user = requireUser();

		final Path pdf = Files.createTempFile( "JAS_",".pdf" );
		try {
			try( OutputStream out = Files.newOutputStream( pdf ) ) {
				transfer( this.download_function_pdforderhistory,user.getAuthToken(),out,listener );
			}
		}
		catch( IOException | RuntimeException ex ) {
			Files.deleteIfExists( pdf );
			throw ex;
		}
		return pdf;
	}

	/**
	 * What one transfer received.
	 */
	/**
	 * @param head the first bytes received as text, to show what the store
	 *        said when it sent a message in place of the file
	 */
	private record Received( long bytes,long crc32,String head ) {
	}

	/**
	 * Checks a part against the size and CRC32 the store lists for it, when
	 * it lists them. An error page in place of the file fails here.
	 */
	private static void verify( final Download.Part part,final Received received ) throws IOException {
		if( part.size() >= 0 && received.bytes() != part.size() )
			throw new IOException( part.serverName() + ": received " + received.bytes() + " bytes, but the store lists " + part.size() // CRLF
					+ ( received.bytes() < 1024 && !received.head().isBlank() ? ". The store answered: \"" + received.head().strip() + "\"" : "" ) );

		// For split files the store lists each part's own CRC32 (seen on
		// zTools: all four parts match), so every part is checked.
		if( part.crc32() >= 0 && received.crc32() != part.crc32() )
			throw new IOException( part.serverName() + ": the data does not match the store's checksum (CRC32 " + received.crc32() + ", expected " + part.crc32() + ")" );

		logger.info( "{}: {} bytes{}{}",part.serverName(),received.bytes(),part.size() >= 0 ? ", size matches" : "",part.crc32() >= 0 ? ", CRC32 matches" : ", no CRC32 listed" );
	}

	/**
	 * Copies one answer to {@code out}, reporting progress, and checks the
	 * byte count against the size the server announced.
	 *
	 * @return the bytes received and their CRC32
	 */
	private static Received transfer( final URL url,final String authToken,final OutputStream out,final TransferListener listener ) throws IOException {
		final URLConnection connection = open( url,authToken );
		final CRC32 crc = new CRC32();
		final byte[] head = new byte[ 512 ];
		int headLength = 0;

		long done = 0;
		final long total;
		try( InputStream in = connection.getInputStream() ) {
			total = connection.getContentLengthLong();
			if( !listener.transferred( 0,total ) )
				throw new InterruptedIOException( "Download cancelled." );

			final byte[] buffer = new byte[ 64 * 1024 ];
			for( int read = in.read( buffer );read != -1;read = in.read( buffer ) ) {
				out.write( buffer,0,read );
				crc.update( buffer,0,read );
				if( headLength < head.length ) {
					final int take = Math.min( read,head.length - headLength );
					System.arraycopy( buffer,0,head,headLength,take );
					headLength += take;
				}
				done += read;
				if( !listener.transferred( done,total ) )
					throw new InterruptedIOException( "Download cancelled." );
			}
		}

		if( total >= 0 && done != total )
			throw new IOException( "The download stopped early: received " + done + " of " + total + " bytes." );

		// Printable text only, for the message.
		return new Received( done,crc.getValue(),new String( head,0,headLength,StandardCharsets.ISO_8859_1 ).replaceAll( "[^\\x20-\\x7E\\r\\n\\t]","?" ) );
	}

	// ---------------------------------------------------------------------
	// Session
	// ---------------------------------------------------------------------

	public Optional<User> getUser() {
		return this.user;
	}

	/**
	 * @return the logged in user
	 * @throws IllegalStateException when nobody is logged in
	 */
	public User requireUser() throws IllegalStateException {
		return this.user.orElseThrow( () -> new IllegalStateException( "Please log in first." ) );
	}

	private static void requireSelection( final Object selection ) {
		if( selection == null )
			throw new IllegalArgumentException( "Nothing is selected." );
	}

	public User login( final String name,final String password ) throws IOException {
		if( name == null || name.isBlank() )
			throw new IllegalArgumentException( "Please enter a user name." );

		return login( Base64.getEncoder().encodeToString( ( name + ":" + ( password == null ? "" : password ) ).getBytes( StandardCharsets.UTF_8 ) ) );
	}

	/**
	 * Reloads the user's data from the server. On failure the current user
	 * stays logged in, unchanged.
	 */
	public User refresh() throws IOException {
		return refresh( requireUser() );
	}

	private User refresh( final User user ) throws IOException {
		return login( user.getAuthToken() );
	}

	public Optional<User> updateCurrency( final Currency currency ) throws IllegalStateException,IOException {
		requireSelection( currency );

		final Optional<Currency> previous = this.currency;
		this.currency = Optional.of( currency );

		if( this.user.isEmpty() )
			return Optional.empty();

		try {
			return Optional.of( refresh( this.user.get() ) );
		}
		catch( IOException | RuntimeException ex ) {
			this.currency = previous;
			throw ex;
		}
	}

	private Currency defaultCurrency() throws IOException {
		return getCurrencies().values().stream().min( Comparator.comparingInt( Currency::getId ) ).orElseThrow( () -> new MarketDataException( "The server sent no currencies." ) );
	}

	/**
	 * Logs in with the token and makes the result the current user. Nothing
	 * changes unless the whole login succeeds.
	 */
	private User login( final String authToken ) throws IOException {
		final Countries countries = getCountries();
		final Products products = getProducts();
		final Purchases myPurchases = getPurchases( products,authToken );

		final User.Builder builder = new User.Builder( this,authToken );
		builder.setCurrency( this.currency.isPresent() ? this.currency.get() : defaultCurrency() );

		final Document userDoc = fetchXml( this.download_function_user,authToken );

		final String id = userDoc.getDocumentElement().getAttribute( "id" ).trim();
		if( id.isEmpty() )
			throw new MarketDataException( "The server did not return a user. Check the user name and password." );
		builder.setId( id );

		try {
			builder.setBalance( required( userDoc,"balance" ) );
		}
		catch( final NumberFormatException nfe ) {
			throw new MarketDataException( "The server sent an unreadable balance '" + optional( userDoc,"balance" ) + "'",nfe );
		}
		builder.setStatus( optional( userDoc,"status" ) );

		for( final Element purchase : elements( userDoc,"purchase" ) ) {
			final String pid = purchase.getTextContent() == null ? "" : purchase.getTextContent().trim();
			try {
				final Purchase bought = myPurchases.get( Integer.parseInt( pid ) );
				if( bought == null )
					logger.debug( "User purchase {} is not in the purchase list",pid );
				else
					builder.addPurchase( bought );
			}
			catch( final NumberFormatException nfe ) {
				logger.warn( "User has an unreadable purchase id '{}'",pid );
			}
		}

		for( final Product wish : getWishlist( products,authToken ) )
			builder.addWish( wish );

		for( final CartEntry entry : getCart( products,authToken ) )
			builder.addCartEntry( entry );

		final Document profile = fetchXml( this.download_function_profile,authToken );

		builder.setNickname( optional( profile,"nickname" ) );
		builder.setFirstname( optional( profile,"firstname" ) );
		builder.setLastname( optional( profile,"lastname" ) );
		builder.setEMail( optional( profile,"email" ) );

		final String countryName = optional( profile,"country" );
		builder.setCountry( countries.values().stream() // CRLF
				.filter( country -> countryName.equals( country.getName() ) ) // CRLF
				.findFirst() // CRLF
				.orElseThrow( () -> new MarketDataException( "Your profile's country '" + countryName + "' is not in the store's country list, so VAT cannot be worked out." ) ) );

		this.user = Optional.of( builder.build() );

		fireUserUpdate( getUser() );

		return this.user.get();
	}

	public void logout() {
		this.user = Optional.empty();

		fireUserUpdate( getUser() );
	}

	public void addUserUpdateListener( final UserUpdateListener listener ) {
		this.listeners.add( UserUpdateListener.class,listener );
	}

	public void removeUserUpdateListener( final UserUpdateListener listener ) {
		this.listeners.remove( UserUpdateListener.class,listener );
	}

	protected void fireUserUpdate( final Optional<User> user ) {
		for( final UserUpdateListener listener : this.listeners.getListeners( UserUpdateListener.class ) )
			try {
				listener.userUpdate( this,user );
			}
			catch( final RuntimeException ex ) {
				logger.error( "A user update listener failed",ex );
			}
	}
}
