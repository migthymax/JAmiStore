package com.amisphere.xml;

import java.io.IOException;
import java.io.InputStream;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Escapes a bare {@code &} that does not start an entity, and turns the raw
 * pound (163) and euro (128) bytes into character references.
 */
public class EncodedXMLEntitiesInputStream extends RewritingInputStream {

	/**
	 * {@link Logger} for logging proposes.
	 */
	@SuppressWarnings( "unused" )
	transient final static private Logger logger = LogManager.getLogger();

	public EncodedXMLEntitiesInputStream( final InputStream in ) {
		super( in );
	}

	@Override
	protected int next() throws IOException {
		final int value = this.delegate.read();

		if( value == '&' ) {
			final StringBuilder reference = new StringBuilder();
			int ch = this.delegate.read();

			// A numeric reference such as &#163; starts with '#'.
			if( ch == '#' ) {
				reference.append( '#' );
				ch = this.delegate.read();
			}

			for( ;Character.isLetterOrDigit( ch );ch = this.delegate.read() )
				reference.append( (char)ch );

			// Did we tidily finish?
			if( ch == ';' && reference.length() > 0 && !"#".contentEquals( reference ) ) {
				queue( reference );
				queue( ch );
			}
			else {
				// Did not terminate properly!
				// Perhaps an & on its own or a malformed reference.
				// Either way, escape the &
				queue( "amp;" );
				queue( reference );
				queue( ch );
			}

			return value;
		}

		if( value == 163 ) {
			queue( "#163; " );
			return '&';
		}

		if( value == 128 ) {
			queue( "#128; " );
			return '&';
		}

		return value;
	}
}
