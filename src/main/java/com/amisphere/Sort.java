package com.amisphere;

import java.util.Comparator;
import java.util.Date;
import java.util.List;

import com.amisphere.market.CartEntry;
import com.amisphere.market.Category;
import com.amisphere.market.Good;
import com.amisphere.market.Product;
import com.amisphere.market.Purchase;

/**
 * One entry of a list's "Sort by" box: a label and the order it stands for.
 * The first entry of each set is the default.
 */
record Sort<G>( String label,Comparator<? super G> order ) {

	@Override
	public String toString() {
		return this.label;
	}

	private static <G extends Good> Comparator<G> byName() {
		return Comparator.comparing( Good::getName,Comparator.nullsLast( String.CASE_INSENSITIVE_ORDER ) );
	}

	private static <G extends Good> Comparator<G> byCategory() {
		final Comparator<G> category = Comparator.comparing( good -> {
			final Category c = good.getCategory();
			return c == null ? null : c.getName();
		},Comparator.nullsLast( String.CASE_INSENSITIVE_ORDER ) );
		return category.thenComparing( byName() );
	}

	/**
	 * For the catalogue and the wish list.
	 */
	static List<Sort<Product>> forProducts() {
		final Comparator<Product> price = Comparator.comparingDouble( Product::getPrice );
		return List.of( // CRLF
				new Sort<>( "Name (A-Z)",byName() ), // CRLF
				new Sort<>( "Name (Z-A)",Sort.<Product> byName().reversed() ), // CRLF
				new Sort<>( "Price (lowest first)",price.thenComparing( byName() ) ), // CRLF
				new Sort<>( "Price (highest first)",price.reversed().thenComparing( byName() ) ), // CRLF
				new Sort<>( "Category",byCategory() ) );
	}

	/**
	 * For the cart. An entry without a price sorts last.
	 */
	static List<Sort<CartEntry>> forCart() {
		final Comparator<CartEntry> price = Comparator.comparing( entry -> entry.getPrice().isPresent() ? entry.getPrice().getAsDouble() : null,Comparator.nullsLast( Comparator.<Double> naturalOrder() ) );
		final Comparator<CartEntry> priceDown = Comparator.comparing( entry -> entry.getPrice().isPresent() ? entry.getPrice().getAsDouble() : null,Comparator.nullsLast( Comparator.<Double> reverseOrder() ) );
		return List.of( // CRLF
				new Sort<>( "Name (A-Z)",byName() ), // CRLF
				new Sort<>( "Name (Z-A)",Sort.<CartEntry> byName().reversed() ), // CRLF
				new Sort<>( "Price (lowest first)",price.thenComparing( byName() ) ), // CRLF
				new Sort<>( "Price (highest first)",priceDown.thenComparing( byName() ) ) );
	}

	/**
	 * For the purchases. A purchase without a date sorts last.
	 */
	static List<Sort<Purchase>> forPurchases() {
		return List.of( // CRLF
				new Sort<>( "Newest first",Comparator.comparing( Purchase::getPurchased,Comparator.nullsLast( Comparator.<Date> reverseOrder() ) ).thenComparing( byName() ) ), // CRLF
				new Sort<>( "Oldest first",Comparator.comparing( Purchase::getPurchased,Comparator.nullsLast( Comparator.<Date> naturalOrder() ) ).thenComparing( byName() ) ), // CRLF
				new Sort<>( "Name (A-Z)",byName() ), // CRLF
				new Sort<>( "Name (Z-A)",Sort.<Purchase> byName().reversed() ), // CRLF
				new Sort<>( "Category",byCategory() ) );
	}
}
