package com.amisphere.xml;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Entry point of the XML repair chain. Besides chaining the other filters it
 * quotes unquoted attribute values: {@code <a id=5>} becomes
 * {@code <a id="5">}.
 */
public class MalformedXMLInputStream extends RewritingInputStream {

	/**
	 * {@link Logger} for logging proposes.
	 */
	@SuppressWarnings( "unused" )
	transient final static private Logger logger = LogManager.getLogger();

	public MalformedXMLInputStream( final InputStream in ) {
		super( new ConvertBRInputStream( new FixBElementsInputStream( new EncodedXMLEntitiesInputStream( new FilterNoneUTF8CharatcersInputStream( new BufferedInputStream( in ) ) ) ) ) );
	}

	@Override
	protected int next() throws IOException {
		final int value = this.delegate.read();
		if( value != '<' )
			return value;

		final StringBuilder tag = new StringBuilder();

		// Inside an attribute value, and whether that value has its own quotes.
		boolean attribute = false;
		boolean quoted = false;

		int red = this.delegate.read();
		for( ;red != -1 && red != '>';red = this.delegate.read() )
			if( attribute ) {
				if( red == '"' )
					attribute = false;
				else if( !quoted && ( red == ' ' || red == '/' ) ) {
					tag.append( '"' );
					attribute = false;
				}

				tag.append( (char)red );
			}
			else {
				tag.append( (char)red );

				if( red == '=' ) {
					attribute = true;

					red = this.delegate.read();
					if( red == -1 )
						break;

					if( red == '>' ) {
						tag.append( '"' );
						break;
					}

					quoted = red == '"';
					if( !quoted )
						tag.append( '"' );

					tag.append( (char)red );
				}
			}

		if( red == '>' && attribute )
			tag.append( '"' );

		queue( tag );
		queue( red );
		return value;
	}
}
