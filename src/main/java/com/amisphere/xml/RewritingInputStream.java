package com.amisphere.xml;

import java.io.IOException;
import java.io.InputStream;

/**
 * Base of the byte filters that repair the store's XML. A subclass reads from
 * {@link #delegate} in {@link #next()} and may queue bytes with
 * {@link #queue(CharSequence)} / {@link #queue(int)}; queued bytes are handed
 * out before {@link #next()} is called again.
 * <p>
 * {@link #queue(int)} ignores -1, so end of stream inside a construct never
 * becomes a byte, and {@link #close()} closes the wrapped stream.
 */
abstract class RewritingInputStream extends InputStream {

	protected final InputStream delegate;

	private final StringBuilder pending = new StringBuilder();

	private int position = 0;

	protected RewritingInputStream( final InputStream in ) {
		this.delegate = in;
	}

	/**
	 * @return the next byte to hand out, or -1 at end of stream
	 */
	protected abstract int next() throws IOException;

	protected final void queue( final CharSequence text ) {
		this.pending.append( text );
	}

	protected final void queue( final int value ) {
		if( value != -1 )
			this.pending.append( (char)value );
	}

	@Override
	public final int read() throws IOException {
		if( this.position < this.pending.length() ) {
			final int value = this.pending.charAt( this.position++ ) & 0xFF;

			if( this.position == this.pending.length() ) {
				this.pending.setLength( 0 );
				this.position = 0;
			}

			return value;
		}

		return next();
	}

	@Override
	public void close() throws IOException {
		this.delegate.close();
	}
}
