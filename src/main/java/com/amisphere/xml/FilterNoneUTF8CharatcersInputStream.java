package com.amisphere.xml;

import java.io.IOException;
import java.io.InputStream;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Replaces the raw middle dot (183) with '*' and the raw registered sign
 * (174) with "(R)".
 */
public class FilterNoneUTF8CharatcersInputStream extends RewritingInputStream {

	/**
	 * {@link Logger} for logging proposes.
	 */
	@SuppressWarnings( "unused" )
	transient final static private Logger logger = LogManager.getLogger();

	public FilterNoneUTF8CharatcersInputStream( final InputStream in ) {
		super( in );
	}

	@Override
	protected int next() throws IOException {
		final int value = this.delegate.read();

		if( value == 183 )
			return '*';

		if( value == 174 ) {
			queue( "R)" );
			return '(';
		}

		return value;
	}
}
