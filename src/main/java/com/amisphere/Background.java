package com.amisphere;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.InterruptedIOException;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.WindowConstants;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Runs slow work (network, downloads) off the event thread behind a small
 * progress window with a Cancel button, so the application stays responsive
 * and the user sees what is happening.
 */
final class Background {

	/**
	 * {@link Logger} for logging proposes.
	 */
	transient final static private Logger logger = LogManager.getLogger();

	/**
	 * What the work reports back; safe to call from the background thread.
	 */
	interface Progress {

		void status( String text );

		/**
		 * @param total the size, or -1 when unknown
		 */
		void bytes( long done,long total );

		boolean cancelled();
	}

	@FunctionalInterface
	interface Work<T> {

		T run( Progress progress ) throws Exception;
	}

	@FunctionalInterface
	interface Done<T> {

		void accept( T result ) throws Exception;
	}

	private Background() {
	}

	/**
	 * Runs {@code work} in the background while a progress window shows
	 * {@code status}. When it succeeds {@code done} runs on the event thread;
	 * a failure is shown as an error; a cancelled run does nothing more.
	 */
	static <T> void run( final Component parent,final String title,final String status,final Work<T> work,final Done<T> done ) {
		final Window owner = parent == null ? null : parent instanceof Window window ? window : SwingUtilities.getWindowAncestor( parent );

		final JDialog dialog = new JDialog( owner,title,Dialog.ModalityType.DOCUMENT_MODAL );
		dialog.setDefaultCloseOperation( WindowConstants.DO_NOTHING_ON_CLOSE );

		final JLabel statusLabel = new JLabel( status );
		final JProgressBar bar = new JProgressBar();
		bar.setIndeterminate( true );
		final JLabel amount = new JLabel( " " );
		final JButton cancel = new JButton( "Cancel" );

		final JPanel content = new JPanel( new BorderLayout( 0,8 ) );
		content.setBorder( BorderFactory.createEmptyBorder( 12,14,12,14 ) );
		final JPanel lines = new JPanel( new GridLayout( 0,1,0,6 ) );
		lines.add( statusLabel );
		lines.add( bar );
		lines.add( amount );
		content.add( lines,BorderLayout.CENTER );
		final JPanel buttons = new JPanel( new FlowLayout( FlowLayout.RIGHT,0,0 ) );
		buttons.add( cancel );
		content.add( buttons,BorderLayout.SOUTH );
		dialog.setContentPane( content );

		final AtomicBoolean cancelled = new AtomicBoolean();
		final AtomicLong lastUpdate = new AtomicLong();

		final Progress progress = new Progress() {

			@Override
			public void status( final String text ) {
				SwingUtilities.invokeLater( () -> statusLabel.setText( text ) );
			}

			@Override
			public void bytes( final long done,final long total ) {
				// At most ten updates a second, plus the last one.
				final long now = System.nanoTime();
				if( done != total && now - lastUpdate.get() < 100_000_000L )
					return;
				lastUpdate.set( now );

				SwingUtilities.invokeLater( () -> {
					if( total > 0 ) {
						bar.setIndeterminate( false );
						bar.setMaximum( 1000 );
						bar.setValue( (int)Math.min( 1000,done * 1000 / total ) );
						amount.setText( size( done ) + " of " + size( total ) );
					}
					else
						amount.setText( size( done ) + " received" );
				} );
			}

			@Override
			public boolean cancelled() {
				return cancelled.get();
			}
		};

		final SwingWorker<T,Void> worker = new SwingWorker<>() {

			@Override
			protected T doInBackground() throws Exception {
				return work.run( progress );
			}

			@Override
			protected void done() {
				dialog.dispose();

				if( cancelled.get() ) {
					logger.info( "{} cancelled",title );
					return;
				}

				final T result;
				try {
					result = get();
				}
				catch( final CancellationException | InterruptedException ex ) {
					return;
				}
				catch( final ExecutionException ex ) {
					final Throwable cause = ex.getCause() == null ? ex : ex.getCause();
					if( !( cause instanceof InterruptedIOException ) )
						Ui.showError( parent,title,cause );
					return;
				}

				Ui.run( parent,title,() -> done.accept( result ) );
			}
		};

		final Runnable doCancel = () -> {
			cancelled.set( true );
			cancel.setEnabled( false );
			statusLabel.setText( "Cancelling..." );
		};
		cancel.addActionListener( event -> doCancel.run() );
		dialog.addWindowListener( new WindowAdapter() {
			@Override
			public void windowClosing( final WindowEvent event ) {
				doCancel.run();
			}
		} );

		worker.execute();

		dialog.pack();
		dialog.setSize( Math.max( dialog.getWidth(),420 ),dialog.getHeight() );
		dialog.setLocationRelativeTo( owner );
		// Modal to its window only: blocks repeat clicks there, while the
		// rest of the application keeps working and repainting.
		dialog.setVisible( true );
	}

	/**
	 * A byte count for people: "512 bytes", "1.4 MB".
	 */
	static String size( final long bytes ) {
		if( bytes < 1024 )
			return bytes + " bytes";
		if( bytes < 1024 * 1024 )
			return String.format( "%.1f KB",bytes / 1024.0 );
		if( bytes < 1024L * 1024 * 1024 )
			return String.format( "%.1f MB",bytes / ( 1024.0 * 1024 ) );
		return String.format( "%.2f GB",bytes / ( 1024.0 * 1024 * 1024 ) );
	}
}
