package net.createmod.ponder.impl.client.scene;

import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;

import com.google.common.collect.Maps;
import com.google.common.collect.Queues;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.createmod.catnip.impl.client.mixin.ParticleEngineAccessor;
import net.createmod.catnip.impl.client.render.TransformingVertexConsumer;
import net.createmod.ponder.api.client.level.PonderLevel;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.ParticleGroupRenderState;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.particles.ParticleLimit;
import org.joml.Matrix4f;

public class PonderWorldParticles {
	private final ParticlesRenderState particleState = new ParticlesRenderState();
	private final Map<ParticleRenderType, ParticleGroup<?>> particles = Maps.newIdentityHashMap();
	private final Queue<Particle> particlesToAdd = Queues.newArrayDeque();
	private final Object2IntOpenHashMap<ParticleLimit> trackedParticleCounts = new Object2IntOpenHashMap<>();
	private final ParticleEngine particleEngine = Minecraft.getInstance().particleEngine;

	PonderLevel world;

	public PonderWorldParticles(PonderLevel world) {
		this.world = world;
	}

	public void addParticle(Particle effect) {
		Optional<ParticleLimit> optional = effect.getParticleLimit();
		if (optional.isPresent()) {
			if (this.hasSpaceInParticleLimit(optional.get())) {
				this.particlesToAdd.add(effect);
				this.updateCount(optional.get(), 1);
			}
		} else {
			this.particlesToAdd.add(effect);
		}
	}

	public void tick() {
		this.particles.forEach((renderType, particleGroup) -> particleGroup.tickParticles());
		Particle particle;
		while ((particle = this.particlesToAdd.poll()) != null) {
			ParticleEngineAccessor accessor = (ParticleEngineAccessor) this.particleEngine;
			this.particles.computeIfAbsent(particle.getGroup(), accessor::callCreateParticleGroup).add(particle);
		}
	}

	public void renderParticles(PoseStack poseStack, SubmitNodeCollector queue, Camera camera, CameraRenderState cameraRenderState, float partialTick) {
		// The queue builds the particles' vertices later, from these same states: clear last frame's here, not
		// right after submitting (that left nothing to draw).
		particleState.reset();

		for (ParticleRenderType renderType : ParticleEngineAccessor.getRENDER_ORDER()) {
			ParticleGroup<?> group = particles.get(renderType);
			if (group != null && !group.isEmpty())
				particleState.add(group.extractRenderState(ParticlesFrustum.INSTANCE, camera, partialTick));
		}

		// Quad particles are drawn by vanilla's particle renderer, which knows nothing of the scene's pose
		// (rotation, zoom, position in the UI): apply it to their vertices, as 1.21.1 did via the model view.
		Matrix4f pose = new Matrix4f(poseStack.last().pose());
		for (ParticleGroupRenderState state : particleState.particles) {
			if (state instanceof QuadParticleRenderState quads) {
				if (!quads.isEmpty())
					queue.submitQuadParticleGroup(new PosedQuadParticles(quads, pose));
			} else {
				state.submit(queue, cameraRenderState);
			}
		}
	}

	/// A view of a quad particle group with every vertex transformed by the scene's pose.
	private static final class PosedQuadParticles extends QuadParticleRenderState {
		private final QuadParticleRenderState particles;
		private final Matrix4f pose;

		PosedQuadParticles(QuadParticleRenderState particles, Matrix4f pose) {
			this.particles = particles;
			this.pose = pose;
		}

		@Override
		public boolean isEmpty() {
			return particles.isEmpty();
		}

		@Override
		public Set<SingleQuadParticle.Layer> layers() {
			return particles.layers();
		}

		@Override
		public void buildLayer(SingleQuadParticle.Layer layer, VertexConsumer builder) {
			TransformingVertexConsumer transforming = new TransformingVertexConsumer();
			PoseStack poseStack = new PoseStack();
			poseStack.last().pose().set(pose);
			transforming.prepare(builder, poseStack);
			particles.buildLayer(layer, transforming);
		}
	}

	protected void updateCount(ParticleLimit limit, int count) {
		this.trackedParticleCounts.addTo(limit, count);
	}

	private boolean hasSpaceInParticleLimit(ParticleLimit limit) {
		return this.trackedParticleCounts.getInt(limit) < limit.limit();
	}

	public void clearEffects() {
		this.particles.clear();
		this.particlesToAdd.clear();
		this.trackedParticleCounts.clear();
	}

	public static class ParticlesFrustum extends Frustum {
		public static final Frustum INSTANCE = new ParticlesFrustum();

		private ParticlesFrustum() {
			super(new Matrix4f(), new Matrix4f());
		}

		@Override
		public boolean pointInFrustum(double x, double y, double z) {
			return true;
		}
	}
}
