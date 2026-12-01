
package com.example.examplemod.client.model;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.entity.model.EntityModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

public class buho<T extends Entity> extends EntityModel<T> {
	private final ModelRenderer body;
	private final ModelRenderer head;
	private final ModelRenderer tail;
	private final ModelRenderer wing_left;
	private final ModelRenderer wing_left_tip;
	private final ModelRenderer wing_right;
	private final ModelRenderer wing_right_tip;
	private final ModelRenderer foot_left;
	private final ModelRenderer foot_right;

	public buho() {
		texWidth = 64;
		texHeight = 64;

		body = new ModelRenderer(this);
		body.setPos(0.0F, 21.0F, 0.0F);
		body.texOffs(0, 0).addBox(-3.0F, -9.0F, -2.0F, 6.0F, 9.0F, 5.0F, 0.0F, false);

		head = new ModelRenderer(this);
		head.setPos(0.0F, 12.0F, 0.0F);
		head.texOffs(22, 0).addBox(-4.0F, -6.0F, -3.0F, 8.0F, 6.0F, 6.0F, 0.0F, false);
		head.texOffs(48, 29).addBox(-4.0F, -9.0F, -1.0F, 2.0F, 3.0F, 2.0F, 0.0F, false);
		head.texOffs(56, 29).addBox(2.0F, -9.0F, -1.0F, 2.0F, 3.0F, 2.0F, 0.0F, false);
		head.texOffs(16, 40).addBox(-1.0F, -3.0F, -4.0F, 2.0F, 2.0F, 1.0F, 0.0F, false);

		tail = new ModelRenderer(this);
		tail.setPos(0.0F, 18.0F, 3.0F);
		tail.texOffs(50, 0).addBox(-2.0F, -1.0F, 0.0F, 4.0F, 6.0F, 2.0F, 0.0F, false);

		wing_left = new ModelRenderer(this);
		wing_left.setPos(-3.0F, 13.0F, 0.0F);
		wing_left.texOffs(0, 14).addBox(-7.0F, 0.0F, -2.0F, 7.0F, 1.0F, 7.0F, 0.0F, false);
		wing_left.texOffs(0, 35).addBox(-3.0F, 0.0F, 5.0F, 3.0F, 1.0F, 4.0F, 0.0F, false);
		wing_left.texOffs(48, 22).addBox(-6.0F, 0.0F, 5.0F, 3.0F, 1.0F, 5.0F, 0.0F, false);

		wing_left_tip = new ModelRenderer(this);
		wing_left_tip.setPos(-7.0F, 1.0F, 1.0F);
		wing_left.addChild(wing_left_tip);
		wing_left_tip.texOffs(0, 22).addBox(-6.0F, -1.0F, -2.0F, 6.0F, 1.0F, 6.0F, 0.0F, false);
		wing_left_tip.texOffs(0, 29).addBox(-2.0F, -1.0F, 4.0F, 3.0F, 1.0F, 5.0F, 0.0F, false);
		wing_left_tip.texOffs(14, 35).addBox(-6.0F, -1.0F, 4.0F, 4.0F, 1.0F, 4.0F, 0.0F, false);

		wing_right = new ModelRenderer(this);
		wing_right.setPos(3.0F, 13.0F, 0.0F);
		wing_right.texOffs(28, 14).addBox(0.0F, 0.0F, -2.0F, 7.0F, 1.0F, 7.0F, 0.0F, false);
		wing_right.texOffs(30, 35).addBox(0.0F, 0.0F, 5.0F, 3.0F, 1.0F, 4.0F, 0.0F, false);
		wing_right.texOffs(16, 29).addBox(3.0F, 0.0F, 5.0F, 3.0F, 1.0F, 5.0F, 0.0F, false);

		wing_right_tip = new ModelRenderer(this);
		wing_right_tip.setPos(7.0F, 1.0F, 1.0F);
		wing_right.addChild(wing_right_tip);
		wing_right_tip.texOffs(24, 22).addBox(0.0F, -1.0F, -2.0F, 6.0F, 1.0F, 6.0F, 0.0F, false);
		wing_right_tip.texOffs(32, 29).addBox(-1.0F, -1.0F, 4.0F, 3.0F, 1.0F, 5.0F, 0.0F, false);
		wing_right_tip.texOffs(44, 35).addBox(2.0F, -1.0F, 4.0F, 4.0F, 1.0F, 4.0F, 0.0F, false);

		foot_left = new ModelRenderer(this);
		foot_left.setPos(-2.0F, 21.0F, -1.0F);
		foot_left.texOffs(0, 40).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 3.0F, 2.0F, 0.0F, false);

		foot_right = new ModelRenderer(this);
		foot_right.setPos(2.0F, 21.0F, -1.0F);
		foot_right.texOffs(8, 40).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 3.0F, 2.0F, 0.0F, false);
	}

	@Override
	public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
		// ============================================================
		// ANIMACION DEL BUHO: ALETEO
		// ============================================================
		// Las alas ya estan abiertas en el modelo, asi que solo suben y bajan
		// alrededor de la posicion horizontal. Si quieres alas quietas en el suelo,
		// envuelve este bloque en: if (!entity.isOnGround()) { ... }

		// Ala completa: 0.7F = velocidad del aleteo, 0.7F = que tanto sube y baja
		float flap = MathHelper.sin(ageInTicks * 0.7F) * 0.7F;
		this.wing_left.zRot = flap;
		this.wing_right.zRot = -flap;

		// Punta del ala (hija del ala): va un poquito atrasada, como una pluma real
		// (el -0.8F es el retraso). Asi el aleteo se ve mas natural.
		float tip = MathHelper.sin(ageInTicks * 0.7F - 0.8F) * 0.4F;
		this.wing_left_tip.zRot = tip;
		this.wing_right_tip.zRot = -tip;

		// Los dos lados llevan signos opuestos porque estan en lados opuestos de x.
		// Si un ala sube cuando la otra baja, invierte el signo de una de las dos.
	}

	@Override
	public void renderToBuffer(MatrixStack matrixStack, IVertexBuilder buffer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		body.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		head.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		tail.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		wing_left.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		wing_right.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		foot_left.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		foot_right.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
	}

	public void setRotationAngle(ModelRenderer modelRenderer, float x, float y, float z) {
		modelRenderer.xRot = x;
		modelRenderer.yRot = y;
		modelRenderer.zRot = z;
	}
}

/*
 * SI TU PROYECTO USA MAPPINGS MCP EN LUGAR DE LOS OFICIALES
 * (se ve en build.gradle: la linea "mappings channel:" dice 'snapshot' o 'stable'),
 * cambia estos nombres en TODO el archivo:
 *
 *   texWidth / texHeight          ->  textureWidth / textureHeight
 *   texOffs(u, v)                 ->  setTextureOffset(u, v)
 *   setPos(x, y, z)               ->  setRotationPoint(x, y, z)
 *   xRot / yRot / zRot            ->  rotateAngleX / rotateAngleY / rotateAngleZ
 *   (pieza).x / .y / .z           ->  (pieza).rotationPointX / rotationPointY / rotationPointZ
 *   setupAnim(...)                ->  setRotationAngles(...)
 *   renderToBuffer(...)           ->  render(...)   (el del modelo, no el de cada pieza)
 *   attackTime                    ->  swingProgress
 */
