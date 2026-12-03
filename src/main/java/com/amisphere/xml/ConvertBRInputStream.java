package com.amisphere.xml;

import java.io.IOException;
import java.io.InputStream;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Turns {@code <br>} into a carriage return, which the product classes turn
 * back into {@code <br/>} for display.
 */
public class ConvertBRInputStream extends RewritingInputStream {

	/**
	 * {@link Logger} for logging proposes.
	 */
	@SuppressWarnings( "unused" )
	transient final static private Logger logger = LogManager.getLogger();

	public ConvertBRInputStream( final InputStream in ) {
		super( in );
	}

	@Override
	protected int next() throws IOException {
		final int value = this.delegate.read();
		if( value != '<' )
			return value;

		final StringBuilder reference = new StringBuilder();
		int ch;
		for( ch = this.delegate.read();Character.isLetterOrDigit( ch );ch = this.delegate.read() )
			reference.append( (char)ch );

		if( ch == '>' && "br".equalsIgnoreCase( reference.toString() ) )
			return '\r';

		queue( reference );
		queue( ch );
		return value;
	}
}
