package rf2.reticles;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/** Length of solid cover on the same eye-to-eye ray used by vanilla sight. */
final class PrecisionCover implements Shapes.DoubleLineConsumer {
    // A little angular tolerance for two layers viewed off-axis.
    static final double LIMIT = 2.5;
    private final BlockGetter level;
    private final ClipContext context;
    private final Vec3 origin, direction;
    private final double length;
    private double x, y, z, near, far, depth;

    private PrecisionCover(LivingEntity viewer, Vec3 start, Vec3 end) {
        level = viewer.m_9236_();
        context = new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer);
        origin = start;
        length = start.m_82554_(end);
        direction = end.m_82546_(start).m_82541_();
    }

    static double measure(LivingEntity viewer, LivingEntity target) {
        Vec3 start = viewer.m_146892_(), end = target.m_146892_();
        PrecisionCover trace = new PrecisionCover(viewer, start, end);
        return BlockGetter.m_151361_(start, end, trace, PrecisionCover::visit, t -> t.depth);
    }

    // Vanilla walks the intersected cells in order. Air gaps contribute nothing,
    // and grazing the edge of a stair or slab only counts the part actually hit.
    private Double visit(BlockPos pos) {
        var state = level.m_8055_(pos);
        if (state.m_60795_()) return null;
        var shape = context.m_45694_(state, level, pos);
        if (shape.m_83281_()) return null;
        x = origin.f_82479_ - pos.m_123341_();
        y = origin.f_82480_ - pos.m_123342_();
        z = origin.f_82481_ - pos.m_123343_();
        if (shape == Shapes.m_83144_()) m_83161_(0, 0, 0, 1, 1, 1);
        else shape.m_83286_(this);
        return depth > LIMIT ? depth : null;
    }

    private boolean clip(double start, double delta, double min, double max) {
        if (Math.abs(delta) < 1e-10) return start >= min && start < max;
        double a = (min - start) / delta, b = (max - start) / delta;
        near = Math.max(near, Math.min(a, b));
        far = Math.min(far, Math.max(a, b));
        return far > near + 1e-7;
    }

    @Override
    public void m_83161_(double x0, double y0, double z0, double x1, double y1, double z1) {
        near = 0;
        far = length;
        if (clip(x, direction.f_82479_, x0, x1) && clip(y, direction.f_82480_, y0, y1)
                && clip(z, direction.f_82481_, z0, z1)) depth += far - near;
    }
}
