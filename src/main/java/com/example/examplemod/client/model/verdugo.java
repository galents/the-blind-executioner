package com.example.examplemod.client.model;

import com.example.examplemod.entity.VerdugoEntity;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.entity.model.EntityModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Vector3d;

public final class verdugo extends EntityModel<VerdugoEntity> {
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);
    private static final double BRAZO = 7.0;

    private final ModelRenderer root = new ModelRenderer(256, 256, 0, 0);
    private final ModelRenderer torso = part(root, 0, -8, 0);
    private final ModelRenderer hood = part(torso, 0, -6, 0);
    private final ModelRenderer frontR = part(torso, -1, 8, -3);
    private final ModelRenderer frontL = part(torso, 0, 8, -3);
    private final ModelRenderer back = part(torso, 0, 8, 2);
    private final ModelRenderer mist = part(torso, 0, 17, 1);
    private final ModelRenderer weapon = part(torso, 0, 0, -7);
    private final ModelRenderer handR = part(weapon, -5, 0, 0);
    private final ModelRenderer handL = part(weapon, 5, 0, 0);
    private final ModelRenderer upperR = part(torso, -7, -4, 0);
    private final ModelRenderer upperL = part(torso, 7, -4, 0);
    private final ModelRenderer foreR = part(torso, 0, 0, 0);
    private final ModelRenderer foreL = part(torso, 0, 0, 0);

    public verdugo() {
        // Cada caja usa su propia isla UV y una separación mínima contra el parpadeo.
        hood.texOffs(0, 0).addBox(-4F, -10F, -2F, 8F, 1F, 7F, 0.0008F, false);
        hood.texOffs(31, 0).addBox(-5F, -9F, -4F, 10F, 2F, 10F, 0.0016F, false);
        hood.texOffs(72, 0).addBox(-5F, -7F, 3F, 10F, 8F, 3F, 0.0024F, false);
        hood.texOffs(99, 0).addBox(-5F, -7F, -4F, 2F, 7F, 8F, 0.0032F, false);
        hood.texOffs(120, 0).addBox(3F, -7F, -4F, 2F, 7F, 8F, 0.0040F, false);
        hood.texOffs(141, 0).addBox(-4F, 0F, -4F, 8F, 2F, 8F, 0.0048F, false);
        hood.texOffs(174, 0).addBox(-3F, -7F, 2F, 6F, 7F, 1F, 0.0056F, false);
        hood.texOffs(189, 0).addBox(-4F, -7F, -5F, 1F, 5F, 1F, 0.0064F, false);
        hood.texOffs(194, 0).addBox(3F, -7F, -5F, 1F, 5F, 1F, 0.0072F, false);
        hood.texOffs(199, 0).addBox(-3F, -8F, -5F, 6F, 1F, 1F, 0.0080F, false);
        hood.texOffs(214, 0).addBox(-3F, 0F, -5F, 6F, 1F, 1F, 0.0088F, false);
        hood.texOffs(229, 0).addBox(-5F, -6F, 5F, 1F, 7F, 1F, 0.0096F, false);
        hood.texOffs(234, 0).addBox(4F, -6F, 5F, 1F, 7F, 1F, 0.0104F, false);
        torso.texOffs(0, 16).addBox(-6F, -5F, -3F, 12F, 12F, 7F, 0.0112F, false);
        torso.texOffs(39, 16).addBox(-5F, -6F, -4F, 10F, 4F, 9F, 0.0120F, false);
        torso.texOffs(78, 16).addBox(-7F, -5F, -4F, 14F, 2F, 9F, 0.0128F, false);
        torso.texOffs(125, 16).addBox(-6F, -3F, -5F, 12F, 1F, 1F, 0.0136F, false);
        torso.texOffs(152, 16).addBox(-5F, -2F, -5F, 10F, 1F, 1F, 0.0144F, false);
        torso.texOffs(175, 16).addBox(-4F, -1F, -4F, 8F, 1F, 1F, 0.0152F, false);
        torso.texOffs(194, 16).addBox(-5F, 0F, -4F, 3F, 7F, 1F, 0.0160F, false);
        torso.texOffs(203, 16).addBox(2F, 0F, -4F, 2F, 7F, 1F, 0.0168F, false);
        torso.texOffs(210, 16).addBox(-6F, 6F, -4F, 12F, 2F, 9F, 0.0176F, false);
        torso.texOffs(0, 36).addBox(-1F, 6F, -5F, 3F, 2F, 1F, 0.0184F, false);
        torso.texOffs(9, 36).addBox(0F, 6F, -6F, 1F, 1F, 1F, 0.0192F, false);
        torso.texOffs(14, 36).addBox(-2F, 7F, 4F, 4F, 2F, 1F, 0.0200F, false);
        frontR.texOffs(25, 36).addBox(-4F, 0F, -1F, 4F, 8F, 2F, 0.0208F, false);
        frontR.texOffs(38, 36).addBox(-4F, 8F, -1F, 1F, 2F, 2F, 0.0216F, false);
        frontR.texOffs(45, 36).addBox(-2F, 8F, -1F, 2F, 3F, 2F, 0.0224F, false);
        frontR.texOffs(54, 36).addBox(-1F, 1F, -2F, 1F, 7F, 1F, 0.0232F, false);
        frontL.texOffs(59, 36).addBox(0F, 0F, -1F, 5F, 7F, 2F, 0.0240F, false);
        frontL.texOffs(74, 36).addBox(1F, 7F, -1F, 2F, 2F, 2F, 0.0248F, false);
        frontL.texOffs(83, 36).addBox(4F, 7F, -1F, 1F, 1F, 2F, 0.0256F, false);
        frontL.texOffs(90, 36).addBox(3F, 1F, -2F, 1F, 6F, 1F, 0.0264F, false);
        back.texOffs(95, 36).addBox(-5F, 0F, 0F, 10F, 8F, 3F, 0.0272F, false);
        back.texOffs(122, 36).addBox(-4F, 8F, 0F, 3F, 3F, 3F, 0.0280F, false);
        back.texOffs(135, 36).addBox(0F, 8F, 1F, 3F, 4F, 2F, 0.0288F, false);
        back.texOffs(146, 36).addBox(2F, 12F, 1F, 1F, 1F, 2F, 0.0296F, false);
        back.texOffs(153, 36).addBox(-4F, 1F, 3F, 2F, 8F, 1F, 0.0304F, false);
        mist.texOffs(160, 36).addBox(-4F, 0F, -2F, 8F, 4F, 6F, 0.0312F, false);
        mist.texOffs(189, 36).addBox(-2F, 4F, -1F, 6F, 3F, 5F, 0.0320F, false);
        mist.texOffs(212, 36).addBox(-1F, 7F, 0F, 4F, 2F, 3F, 0.0328F, false);
        mist.texOffs(227, 36).addBox(0F, 9F, 1F, 2F, 2F, 2F, 0.0336F, false);
        mist.texOffs(236, 36).addBox(-5F, 5F, 0F, 1F, 1F, 1F, 0.0344F, false);
        mist.texOffs(241, 36).addBox(5F, 4F, 2F, 1F, 1F, 1F, 0.0352F, false);
        mist.texOffs(246, 36).addBox(3F, 10F, 3F, 1F, 1F, 1F, 0.0360F, false);
        upperR.texOffs(0, 48).addBox(-2F, -1F, -2F, 4F, 7F, 4F, 0.0368F, false);
        upperR.texOffs(17, 48).addBox(-3F, 0F, -3F, 6F, 3F, 6F, 0.0376F, false);
        upperR.texOffs(42, 48).addBox(-3F, -1F, -3F, 6F, 1F, 6F, 0.0384F, false);
        upperR.texOffs(67, 48).addBox(-2F, 3F, -3F, 4F, 1F, 1F, 0.0392F, false);
        foreR.texOffs(78, 48).addBox(-2F, -1F, -2F, 4F, 8F, 4F, 0.0400F, false);
        foreR.texOffs(95, 48).addBox(-2F, 4F, -2F, 4F, 2F, 4F, 0.0408F, false);
        foreR.texOffs(112, 48).addBox(-2F, 6F, -2F, 4F, 1F, 4F, 0.0416F, false);
        handR.texOffs(129, 48).addBox(-2F, -2F, -2F, 4F, 4F, 4F, 0.0424F, false);
        handR.texOffs(146, 48).addBox(-1F, -2F, -3F, 1F, 3F, 1F, 0.0432F, false);
        handR.texOffs(151, 48).addBox(1F, -2F, -3F, 1F, 3F, 1F, 0.0440F, false);
        upperL.texOffs(156, 48).addBox(-2F, -1F, -2F, 4F, 7F, 4F, 0.0448F, false);
        upperL.texOffs(173, 48).addBox(-3F, 0F, -3F, 6F, 3F, 6F, 0.0456F, false);
        upperL.texOffs(198, 48).addBox(-3F, -1F, -3F, 6F, 1F, 6F, 0.0464F, false);
        upperL.texOffs(223, 48).addBox(-2F, 3F, -3F, 4F, 1F, 1F, 0.0472F, false);
        foreL.texOffs(234, 48).addBox(-2F, -1F, -2F, 4F, 8F, 4F, 0.0480F, false);
        foreL.texOffs(0, 61).addBox(-2F, 4F, -2F, 4F, 2F, 4F, 0.0488F, false);
        foreL.texOffs(17, 61).addBox(-2F, 6F, -2F, 4F, 1F, 4F, 0.0496F, false);
        handL.texOffs(34, 61).addBox(-2F, -2F, -2F, 4F, 4F, 4F, 0.0504F, false);
        handL.texOffs(51, 61).addBox(-1F, -2F, -3F, 1F, 3F, 1F, 0.0512F, false);
        handL.texOffs(56, 61).addBox(1F, -2F, -3F, 1F, 3F, 1F, 0.0520F, false);
        weapon.texOffs(61, 61).addBox(-18F, -1F, -1F, 38F, 2F, 2F, 0.0528F, false);
        weapon.texOffs(142, 61).addBox(-16F, -2F, -2F, 3F, 4F, 4F, 0.0536F, false);
        weapon.texOffs(157, 61).addBox(18F, -2F, -2F, 3F, 4F, 4F, 0.0544F, false);
        weapon.texOffs(172, 61).addBox(-7F, -2F, -1F, 5F, 4F, 2F, 0.0552F, false);
        weapon.texOffs(187, 61).addBox(3F, -2F, -1F, 6F, 4F, 2F, 0.0560F, false);
        weapon.texOffs(204, 61).addBox(-24F, -1F, -1F, 8F, 2F, 2F, 0.0568F, false);
        weapon.texOffs(225, 61).addBox(-26F, 0F, -1F, 2F, 1F, 2F, 0.0576F, false);
        weapon.texOffs(234, 61).addBox(-21F, -6F, -1F, 3F, 5F, 2F, 0.0584F, false);
        weapon.texOffs(0, 70).addBox(-24F, -8F, -1F, 5F, 3F, 2F, 0.0592F, false);
        weapon.texOffs(15, 70).addBox(-26F, -9F, -1F, 3F, 3F, 2F, 0.0600F, false);
        weapon.texOffs(26, 70).addBox(-26F, -6F, -1F, 2F, 2F, 2F, 0.0608F, false);
        weapon.texOffs(35, 70).addBox(-20F, 1F, -1F, 3F, 4F, 2F, 0.0616F, false);
        weapon.texOffs(46, 70).addBox(-23F, 4F, -1F, 5F, 2F, 2F, 0.0624F, false);
        weapon.texOffs(61, 70).addBox(-24F, 5F, -1F, 2F, 2F, 2F, 0.0632F, false);
    }

    private static ModelRenderer part(ModelRenderer parent, float x, float y, float z) {
        ModelRenderer result = new ModelRenderer(256, 256, 0, 0);
        result.setPos(x, y, z);
        parent.addChild(result);
        return result;
    }

    @Override
    public void setupAnim(VerdugoEntity entity, float stride, float speed, float age,
                          float headYaw, float headPitch) {
        float drift = MathHelper.sin(age * 0.15F);
        float glide = MathHelper.clamp(speed, 0F, 1F);
        float partial = MathHelper.clamp(age - entity.tickCount, 0F, 1F);
        float impact = entity.ticksDesdeImpacto(partial);

        float ready = 0F;
        float strike = 0F;
        if (impact >= -VerdugoEntity.TICKS_PREPARACION && impact < 0F) {
            ready = smooth((impact + VerdugoEntity.TICKS_PREPARACION) / 7F);
            // Prepara durante siete ticks y acelera en los últimos tres.
            strike = smooth((impact + 3F) / 3F);
            ready *= 1F - strike;
        } else if (impact >= 0F && impact < VerdugoEntity.TICKS_RECUPERACION) {
            strike = 1F - smooth(impact / VerdugoEntity.TICKS_RECUPERACION);
        }

        root.y = (0.7F + 0.42F * glide) * drift - 0.8F * ready + 0.9F * strike;
        torso.xRot = 0.11F * glide - 0.16F * ready + 0.23F * strike;
        torso.yRot = 0.06F * MathHelper.sin(stride * 0.65F) * glide
                + 0.26F * ready - 0.32F * strike;
        hood.yRot = MathHelper.clamp(headYaw * DEG_TO_RAD, -0.50F, 0.50F) - torso.yRot * 0.65F;
        hood.xRot = MathHelper.clamp(headPitch * DEG_TO_RAD, -0.24F, 0.24F) - torso.xRot * 0.65F;
        hood.zRot = 0.035F * drift;
        frontR.xRot = 0.06F * MathHelper.sin(age * 0.19F) + 0.13F * glide - 0.18F * strike;
        frontL.xRot = 0.07F * MathHelper.sin(age * 0.17F - 1F) + 0.16F * glide - 0.12F * strike;
        frontL.zRot = 0.06F - 0.05F * drift;
        frontR.zRot = -0.05F - 0.04F * drift;
        back.xRot = 0.09F * MathHelper.sin(age * 0.15F - 1F) + glide * 0.27F + strike * 0.24F;
        mist.xRot = glide * 0.31F + 0.11F * MathHelper.sin(age * 0.16F - 2F);
        mist.zRot = 0.17F * MathHelper.sin(age * 0.13F - 1F);
        mist.y = 17F + 0.44F * MathHelper.sin(age * 0.22F - 2F);

        weapon.setPos(0F, 0.4F + 0.24F * drift - 4.8F * ready + 1.3F * strike,
                -7F + 2.6F * ready - 2.5F * strike);
        weapon.zRot = 0.44F + 0.035F * drift + 0.58F * ready - 0.85F * strike;
        weapon.yRot = 0.08F + 0.38F * ready - 0.72F * strike;

        conectarBrazo(upperR, foreR, handR.x, -1);
        conectarBrazo(upperL, foreL, handL.x, 1);
    }

    private static float smooth(float value) {
        float t = MathHelper.clamp(value, 0F, 1F);
        return t * t * (3F - 2F * t);
    }

    private void conectarBrazo(ModelRenderer upper, ModelRenderer fore, float grip, int side) {
        // Aplica rotación Y y luego Z, en el mismo orden efectivo que ModelRenderer.
        float x = grip * MathHelper.cos(weapon.yRot);
        Vector3d wrist = new Vector3d(weapon.x + x * MathHelper.cos(weapon.zRot),
                weapon.y + x * MathHelper.sin(weapon.zRot),
                weapon.z - grip * MathHelper.sin(weapon.yRot));
        Vector3d shoulder = new Vector3d(upper.x, upper.y, upper.z);
        Vector3d delta = wrist.subtract(shoulder);
        Vector3d direction = delta.normalize();
        Vector3d bend = new Vector3d(side * 0.72, 1.0, 0.37);
        bend = bend.subtract(direction.scale(bend.dot(direction))).normalize();
        double half = delta.length() * 0.5;
        double offset = Math.sqrt(Math.max(0, BRAZO * BRAZO - half * half));
        Vector3d elbow = shoulder.add(delta.scale(0.5)).add(bend.scale(offset));

        aim(upper, elbow.subtract(shoulder));
        fore.setPos((float) elbow.x, (float) elbow.y, (float) elbow.z);
        aim(fore, wrist.subtract(elbow));
    }

    private static void aim(ModelRenderer part, Vector3d direction) {
        Vector3d unit = direction.normalize();
        part.xRot = (float) Math.asin(MathHelper.clamp(unit.z, -1.0, 1.0));
        part.zRot = (float) Math.atan2(-unit.x, unit.y);
    }

    @Override
    public void renderToBuffer(MatrixStack stack, IVertexBuilder buffer, int light,
                               int overlay, float red, float green, float blue, float alpha) {
        root.render(stack, buffer, light, overlay, red, green, blue, alpha);
    }
}
