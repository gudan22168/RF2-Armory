package rf2.reticles;

/** Physical side for a single visual tracer: -1 left, +1 right, 0 ordinary TaCZ shot. */
public interface PairedTracer {
    byte rf2$side();
    void rf2$side(byte side);
}
