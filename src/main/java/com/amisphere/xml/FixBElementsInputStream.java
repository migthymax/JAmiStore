package com.amisphere.xml;

import java.io.IOException;
import java.io.InputStream;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Repairs the store's half-bracketed bold markup: {@code [b>} becomes
 * {@code <b>}, {@code <b]*} becomes {@code <b>*} and {@code <b ]} becomes
 * {@code <b >}.
 */
public class FixBElementsInputStream extends RewritingInputStream {

	/**
	 * {@link Logger} for logging proposes.
	 */
	@SuppressWarnings( "unused" )
	transient final static private Logger logger = LogManager.getLogger();

	public FixBElementsInputStream( final InputStream in ) {
		super( in );
	}

	@Override
	protected int next() throws IOException {
		final int value = this.delegate.read();

		if( value == '<' ) {
			final StringBuilder tag = new StringBuilder();

			int ch;
			for( ch = this.delegate.read();Character.isLetterOrDigit( ch );ch = this.delegate.read() )
				tag.append( (char)ch );

			if( ch == ']' ) {
				final int red = this.delegate.read();
				tag.append( red == '*' ? '>' : ']' );
				queue( tag );
				queue( red );
			}
			else if( ch == ' ' ) {
				final int red = this.delegate.read();
				tag.append( ' ' );
				queue( tag );
				if( red == ']' )
					queue( ">" );
				else
					queue( red );
			}
			else {
				queue( tag );
				queue( ch );
			}

			return value;
		}

		if( value == '[' ) {
			final int red = this.delegate.read();
			if( red != 'b' ) {
				queue( red );
				return value;
			}

			final int closing = this.delegate.read();
			if( closing == '>' ) {
				queue( "b>" );
				return '<';
			}

			queue( red );
			queue( closing );
			return value;
		}

		return value;
	}
}
