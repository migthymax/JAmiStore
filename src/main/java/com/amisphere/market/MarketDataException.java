package com.amisphere.market;

import java.io.IOException;

/**
 * The server answered, but the answer could not be used: malformed XML, a
 * required element missing, or a value that does not parse. It extends
 * {@link IOException} so callers handle it with the other server failures.
 */
public class MarketDataException extends IOException {

	/**
	 * Auto generated serialUID
	 */
	private static final long serialVersionUID = 4302447512914410379L;

	public MarketDataException( final String message ) {
		super( message );
	}

	public MarketDataException( final String message,final Throwable cause ) {
		super( message,cause );
	}
}
