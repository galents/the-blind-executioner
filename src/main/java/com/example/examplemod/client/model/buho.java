package com.example.examplemod.client.model;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.entity.model.EntityModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import java.util.WeakHashMap;

public class buho<T extends Entity> extends EntityModel<T> {
    private final ModelRenderer root, body, head, tail, wingL, tipL, footL, wingR, tipR, footR;
    public buho() {
        texWidth = texHeight = 128;
        root = new ModelRenderer(this);
        root.setPos(0F,0F,0F);
        body = new ModelRenderer(this);
        body.setPos(0F,21F,0F);
        root.addChild(body);
        body.texOffs(0,0).addBox(-3F,-9F,-2F,6F,9F,5F);
        head = new ModelRenderer(this);
        head.setPos(0F,12F,0F);
        root.addChild(head);
        head.texOffs(22,0).addBox(-4F,-6F,-3F,8F,6F,6F);
        head.texOffs(48,29).addBox(-4F,-9F,-1F,2F,3F,2F);
        head.texOffs(56,29).addBox(2F,-9F,-1F,2F,3F,2F);
        head.texOffs(16,40).addBox(-1F,-3F,-4F,2F,2F,1F);
        tail = new ModelRenderer(this);
        tail.setPos(0F,18F,3F);
        root.addChild(tail);
        tail.texOffs(50,0).addBox(-2F,-1F,0F,4F,6F,2F);
        wingL = new ModelRenderer(this);
        wingL.setPos(-3F,13F,0F);
        root.addChild(wingL);
        wingL.texOffs(0,14).addBox(-7F,0F,-2F,7F,1F,7F);
        wingL.texOffs(0,35).addBox(-3F,0F,5F,3F,1F,4F);
        wingL.texOffs(48,22).addBox(-6F,0F,5F,3F,1F,5F);
        wingL.texOffs(64,0).addBox(-2.0F,-0.35F,-1.0F,1F,1F,5F);
        wingL.texOffs(80,0).addBox(-3.8F,-0.38999999999999996F,-0.5F,1F,1F,5F);
        wingL.texOffs(64,0).addBox(-5.6F,-0.43F,0.0F,1F,1F,5F);
        tipL = new ModelRenderer(this);
        tipL.setPos(-7F,1F,1F);
        wingL.addChild(tipL);
        tipL.texOffs(0,22).addBox(-6F,-1F,-2F,6F,1F,6F);
        tipL.texOffs(0,29).addBox(-2F,-1F,4F,3F,1F,5F);
        tipL.texOffs(14,35).addBox(-6F,-1F,4F,4F,1F,4F);
        tipL.texOffs(96,0).addBox(-1F,-0.83F,6.2F,1F,1F,3F);
        tipL.texOffs(96,0).addBox(-3F,-0.83F,5.7F,1F,1F,3F);
        tipL.texOffs(96,0).addBox(-5F,-0.83F,5.2F,1F,1F,3F);
        footL = new ModelRenderer(this);
        footL.setPos(-2F,21F,-1F);
        root.addChild(footL);
        footL.texOffs(0,40).addBox(-1F,0F,-1F,2F,3F,2F);
        footL.texOffs(80,16).addBox(-1.05F,2.01F,-2.0F,1F,1F,2F);
        footL.texOffs(80,16).addBox(0.050000000000000044F,2.01F,-2.0F,1F,1F,2F);
        head.texOffs(80,0).addBox(-3.9F,-5.12F,-3.28F,2F,1F,1F);
        head.texOffs(96,0).addBox(-3.85F,-8.75F,-1.27F,1F,3F,1F);
        head.texOffs(64,0).addBox(-3.9F,-1.8F,-2.8F,1F,2F,2F);
        body.texOffs(80,0).addBox(-2.4F,-7.1F,-2.24F,1F,2F,1F);
        body.texOffs(64,0).addBox(-1.6F,-4.5F,-2.25F,1F,2F,1F);
        tail.texOffs(96,0).addBox(-1.9F,2F,1.24F,1F,4F,1F);
        wingR = new ModelRenderer(this);
        wingR.setPos(3F,13F,0F);
        root.addChild(wingR);
        wingR.texOffs(28,14).addBox(0F,0F,-2F,7F,1F,7F);
        wingR.texOffs(30,35).addBox(0F,0F,5F,3F,1F,4F);
        wingR.texOffs(16,29).addBox(3F,0F,5F,3F,1F,5F);
        wingR.texOffs(64,0).addBox(1.0F,-0.35F,-1.0F,1F,1F,5F);
        wingR.texOffs(80,0).addBox(2.8F,-0.38999999999999996F,-0.5F,1F,1F,5F);
        wingR.texOffs(64,0).addBox(4.6F,-0.43F,0.0F,1F,1F,5F);
        tipR = new ModelRenderer(this);
        tipR.setPos(7F,1F,1F);
        wingR.addChild(tipR);
        tipR.texOffs(24,22).addBox(0F,-1F,-2F,6F,1F,6F);
        tipR.texOffs(32,29).addBox(-1F,-1F,4F,3F,1F,5F);
        tipR.texOffs(44,35).addBox(2F,-1F,4F,4F,1F,4F);
        tipR.texOffs(96,0).addBox(0F,-0.83F,6.2F,1F,1F,3F);
        tipR.texOffs(96,0).addBox(2F,-0.83F,5.7F,1F,1F,3F);
        tipR.texOffs(96,0).addBox(4F,-0.83F,5.2F,1F,1F,3F);
        footR = new ModelRenderer(this);
        footR.setPos(2F,21F,-1F);
        root.addChild(footR);
        footR.texOffs(8,40).addBox(-1F,0F,-1F,2F,3F,2F);
        footR.texOffs(80,16).addBox(-1.05F,2.01F,-2.0F,1F,1F,2F);
        footR.texOffs(80,16).addBox(0.050000000000000044F,2.01F,-2.0F,1F,1F,2F);
        head.texOffs(80,0).addBox(1.9F,-5.12F,-3.28F,2F,1F,1F);
        head.texOffs(96,0).addBox(2.85F,-8.75F,-1.27F,1F,3F,1F);
        head.texOffs(64,0).addBox(2.9F,-1.8F,-2.8F,1F,2F,2F);
        body.texOffs(80,0).addBox(1.4F,-7.1F,-2.24F,1F,2F,1F);
        body.texOffs(64,0).addBox(0.6F,-4.5F,-2.25F,1F,2F,1F);
        tail.texOffs(96,0).addBox(0.9F,2F,1.24F,1F,4F,1F);
    }

    private static class Transition {
        float start, target, since;
    }
    private final WeakHashMap<T, Transition> transitions = new WeakHashMap<>();

    private float flight(T entity, float age) {
        Transition s = transitions.computeIfAbsent(entity, key -> new Transition());
        float t = MathHelper.clamp((age - s.since) / 6F, 0F, 1F);
        float pose = s.start + (s.target - s.start) * t * t * (3F - 2F*t);
        float target = entity.isOnGround() || entity.isInWater() ? 0F : 1F;
        if (target != s.target) {
            s.start = pose;
            s.target = target;
            s.since = age;
        }
        return pose;
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float amount, float age, float yaw, float pitch) {
        float air = flight(entity, age);
        float ground = 1F - air;
        float phase = age * .58F + entity.getId() % 31;
        float beat = MathHelper.sin(phase);
        float step = MathHelper.sin(limbSwing * .8F) * MathHelper.clamp(amount*2F,0F,1F) * ground;
        root.y = -.26F * Math.abs(step) + air * .36F * MathHelper.sin(phase - .55F);
        body.xRot = .022F * MathHelper.sin(age*.13F) * ground;
        // El ala izquierda se extiende hacia -X: un giro negativo la pliega hacia abajo.
        wingL.zRot = -1.34F*ground + air*(.68F*beat + .10F*MathHelper.sin(phase*2F));
        wingR.zRot = -wingL.zRot;
        wingL.yRot = .53F*ground + air*.09F*MathHelper.cos(phase);
        wingR.yRot = -wingL.yRot;
        tipL.zRot = -.28F*ground + air*.46F*MathHelper.sin(phase-.9F);
        tipR.zRot = -tipL.zRot;
        tipL.yRot = .59F*ground;
        tipR.yRot = -tipL.yRot;
        tail.xRot = .07F + air*(.17F+.11F*MathHelper.sin(phase-1.1F));
        footL.xRot = air*.60F + step*.48F;
        footR.xRot = air*.60F - step*.48F;
        head.yRot = MathHelper.clamp(yaw*.017453292F,-1.1F,1.1F);
        head.xRot = MathHelper.clamp(pitch*.017453292F,-.4F,.45F) + .045F*step;
        head.zRot = MathHelper.sin(age*.085F)*.075F*ground;
    }

    @Override
    public void renderToBuffer(MatrixStack stack, IVertexBuilder vertices, int light,
                               int overlay, float red, float green, float blue, float alpha) {
        root.render(stack,vertices,light,overlay,red,green,blue,alpha);
    }

    public void setRotationAngle(ModelRenderer part,float x,float y,float z) {
        part.xRot=x;
        part.yRot=y;
        part.zRot=z;
    }
}
