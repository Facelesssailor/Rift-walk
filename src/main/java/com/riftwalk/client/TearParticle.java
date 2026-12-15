package com.riftwalk.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

public class TearParticle extends TextureSheetParticle {
   private final TearParticle.Kind kind;
   private final float spin;
   private final float phase;

   protected TearParticle(
      ClientLevel var1, double var2, double var4, double var6, double var8, double var10, double var12, SpriteSet var14, TearParticle.Kind var15
   ) {
      super(var1, var2, var4, var6, var8, var10, var12);
      this.kind = var15;
      this.xd = var8;
      this.yd = var10;
      this.zd = var12;
      this.pickSprite(var14);
      this.phase = this.random.nextFloat() * 6.28F;
      switch (var15) {
         case LEAF:
            this.quadSize = 0.09F + this.random.nextFloat() * 0.05F;
            this.lifetime = 90 + this.random.nextInt(70);
            this.gravity = 0.012F;
            this.friction = 0.95F;
            this.spin = (this.random.nextFloat() - 0.5F) * 0.3F;
            break;
         case BLADE:
            this.quadSize = 0.07F + this.random.nextFloat() * 0.04F;
            this.lifetime = 50 + this.random.nextInt(40);
            this.gravity = 0.006F;
            this.friction = 0.95F;
            this.spin = (this.random.nextFloat() - 0.5F) * 0.45F;
            break;
         default:
            this.quadSize = 0.1F + this.random.nextFloat() * 0.04F;
            this.lifetime = 22 + this.random.nextInt(16);
            this.gravity = 0.0F;
            this.friction = 1.0F;
            this.spin = 0.0F;
            this.hasPhysics = false;
      }

      this.roll = this.random.nextFloat() * 6.28F;
      this.oRoll = this.roll;
   }

   public void tick() {
      this.oRoll = this.roll;
      super.tick();
      if (!this.removed) {
         if (this.kind == TearParticle.Kind.RAIN) {
            this.alpha = Mth.clamp(Math.min(this.age / 4.0F, (this.lifetime - this.age) / 8.0F), 0.0F, 1.0F) * 0.8F;
         } else {
            float var1 = this.age * 0.22F + this.phase;
            this.xd = this.xd + Mth.sin(var1) * 0.006;
            this.zd = this.zd + Mth.cos(var1 * 0.8F) * 0.006;
            this.roll = this.roll + this.spin * (0.6F + 0.4F * Mth.sin(var1 * 0.5F));
            if (this.onGround) {
               this.xd *= 0.6;
               this.zd *= 0.6;
               this.spinDown();
            }

            if (this.lifetime - this.age < 15) {
               this.alpha = (this.lifetime - this.age) / 15.0F;
            }
         }
      }
   }

   private void spinDown() {
      this.roll = this.oRoll;
   }

   public ParticleRenderType getRenderType() {
      return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
   }

   public static ParticleProvider<SimpleParticleType> provider(SpriteSet var0, TearParticle.Kind var1) {
      return (var2, var3, var4, var6, var8, var10, var12, var14) -> new TearParticle(var3, var4, var6, var8, var10, var12, var14, var0, var1);
   }

   public static void tint(Particle var0, int var1, float var2) {
      if (var0 instanceof TearParticle var3) {
         var3.setColor((var1 >> 16 & 0xFF) / 255.0F, (var1 >> 8 & 0xFF) / 255.0F, (var1 & 0xFF) / 255.0F);
         var3.alpha = var2;
      }
   }

   public enum Kind {
      LEAF,
      BLADE,
      RAIN;
   }
}
