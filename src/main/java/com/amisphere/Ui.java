package com.amisphere;

import java.awt.Component;
import java.awt.Desktop;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.ImageIcon;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Error handling shared by the windows: every user action runs through
 * {@link #run(Component,String,Action)}, so a failure of any kind is logged
 * and shown instead of being lost on the event thread.
 */
final class Ui {

	/**
	 * {@link Logger} for logging proposes.
	 */
	transient final static private Logger logger = LogManager.getLogger();

	/**
	 * A user action that may fail.
	 */
	@FunctionalInterface
	interface Action {

		void run() throws Exception;
	}

	private Ui() {
	}

	/**
	 * Runs {@code action}; on any failure logs it and tells the user what could
	 * not be done.
	 *
	 * @param what what the action does, for the message, e.g. "Add to cart"
	 * @return true when the action completed
	 */
	static boolean run( final Component parent,final String what,final Action action ) {
		try {
			action.run();
			return true;
		}
		catch( final Exception ex ) {
			showError( parent,what,ex );
			return false;
		}
	}

	static void showError( final Component parent,final String what,final Throwable ex ) {
		if( ex instanceof IllegalStateException || ex instanceof IllegalArgumentException )
			logger.info( "{}: {}",what,ex.getMessage() );
		else
			logger.error( "{} failed",what,ex );

		final Runnable show = () -> JOptionPane.showMessageDialog( parent,describe( ex ),what,JOptionPane.ERROR_MESSAGE );
		if( SwingUtilities.isEventDispatchThread() )
			show.run();
		else
			SwingUtilities.invokeLater( show );
	}

	/**
	 * True while the dialog for an uncaught error is open.
	 */
	private static final AtomicBoolean showingUncaught = new AtomicBoolean();

	/**
	 * Handler for errors that escaped every action. It logs each one but
	 * shows only one dialog at a time, so an error that repeats on every
	 * repaint cannot flood the screen with dialogs.
	 */
	static void uncaught( final Thread thread,final Throwable ex ) {
		logger.error( "Uncaught error in {}",thread.getName(),ex );

		if( !showingUncaught.compareAndSet( false,true ) )
			return;

		final Runnable show = () -> {
			try {
				JOptionPane.showMessageDialog( null,describe( ex ),"Unexpected error",JOptionPane.ERROR_MESSAGE );
			}
			finally {
				showingUncaught.set( false );
			}
		};
		if( SwingUtilities.isEventDispatchThread() )
			show.run();
		else
			SwingUtilities.invokeLater( show );
	}

	/**
	 * A message for the user; never empty.
	 */
	static String describe( final Throwable ex ) {
		if( ex instanceof UnknownHostException )
			return "Cannot reach the store (unknown host " + ex.getMessage() + "). Check the internet connection.";
		if( ex instanceof ConnectException )
			return "Cannot connect to the store (" + ex.getMessage() + "). Check the internet connection.";
		if( ex instanceof SocketTimeoutException )
			return "The store did not answer in time. Try again later.";

		final String message = ex.getMessage();
		if( message == null || message.isBlank() )
			return "Unexpected error: " + ex.getClass().getSimpleName() + ". See the log for details.";

		if( ex instanceof IOException || ex instanceof IllegalStateException || ex instanceof IllegalArgumentException )
			return message;

		return "Unexpected error: " + message + ". See the log for details.";
	}

	/**
	 * An icon for an image that may be missing.
	 */
	static ImageIcon icon( final BufferedImage image ) {
		return image == null ? new ImageIcon( new BufferedImage( 64,64,BufferedImage.TYPE_INT_ARGB ) ) : new ImageIcon( image );
	}

	/**
	 * Shows a downloaded file: its folder when the system can, else the file
	 * itself, else its path.
	 */
	static void reveal( final Component parent,final File file ) throws IOException {
		// Java cannot select a file in Explorer, so ask Explorer directly.
		if( System.getProperty( "os.name","" ).startsWith( "Windows" ) ) {
			new ProcessBuilder( "explorer.exe","/select," + file.getAbsolutePath() ).start();
			return;
		}

		if( Desktop.isDesktopSupported() ) {
			final Desktop desktop = Desktop.getDesktop();

			if( desktop.isSupported( Desktop.Action.BROWSE_FILE_DIR ) ) {
				desktop.browseFileDirectory( file );
				return;
			}
			if( desktop.isSupported( Desktop.Action.OPEN ) && file.getParentFile() != null ) {
				desktop.open( file.getParentFile() );
				return;
			}
		}

		JOptionPane.showMessageDialog( parent,"Saved to " + file.getAbsolutePath(),"Download",JOptionPane.INFORMATION_MESSAGE );
	}

	/**
	 * Opens a file with its default application, or tells the user where it is.
	 */
	static void open( final Component parent,final File file ) throws IOException {
		if( Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported( Desktop.Action.OPEN ) )
			Desktop.getDesktop().open( file );
		else
			JOptionPane.showMessageDialog( parent,"Saved to " + file.getAbsolutePath(),"Download",JOptionPane.INFORMATION_MESSAGE );
	}
}
