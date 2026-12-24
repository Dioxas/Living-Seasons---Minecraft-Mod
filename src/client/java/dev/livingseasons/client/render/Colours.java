package dev.livingseasons.client.render;

/** Arithmetic on packed colours without allocating anything. */
public final class Colours {
	private Colours() {
	}

	/** An opaque colour between a and b. */
	public static int mix(double t, int a, int b) {
		if (t <= 0) {
			return a | 0xFF000000;
		}
		if (t >= 1) {
			return b | 0xFF000000;
		}
		int weight = (int) (t * 256);
		int rb = ((a & 0xFF00FF) * (256 - weight) + (b & 0xFF00FF) * weight >>> 8) & 0xFF00FF;
		int g = ((a & 0xFF00) * (256 - weight) + (b & 0xFF00) * weight >>> 8) & 0xFF00;
		return 0xFF000000 | rb | g;
	}

	public static int alpha(int colour, double alpha) {
		return colour & 0xFFFFFF | (int) Math.round(Math.clamp(alpha, 0.0, 1.0) * 255) << 24;
	}

	public static int grey(double brightness) {
		int v = (int) Math.round(Math.clamp(brightness, 0.0, 1.0) * 255);
		return 0xFF000000 | v << 16 | v << 8 | v;
	}
}