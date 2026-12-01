
package com.example.examplemod.client.model;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.entity.model.EntityModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

public class cuervo<T extends Entity> extends EntityModel<T> {
	private final ModelRenderer body;
	private final ModelRenderer head;
	private final ModelRenderer wing_left;
	private final ModelRenderer wing_right;
	private final ModelRenderer tail;
	private final ModelRenderer leg_left;
	private final ModelRenderer leg_right;

	public cuervo() {
		texWidth = 64;
		texHeight = 64;

		body = new ModelRenderer(this);
		body.setPos(0.0F, 19.0F, 0.0F);
		body.texOffs(0, 0).addBox(-3.0F, -5.0F, -4.0F, 6.0F, 5.0F, 9.0F, 0.0F, false);

		head = new ModelRenderer(this);
		head.setPos(0.0F, 14.0F, -4.0F);
		head.texOffs(20, 14).addBox(-2.0F, -3.0F, -4.0F, 4.0F, 4.0F, 5.0F, 0.0F, false);
		head.texOffs(16, 28).addBox(-1.0F, -2.0F, -8.0F, 2.0F, 2.0F, 4.0F, 0.0F, false);
		head.texOffs(52, 28).addBox(-1.0F, 0.0F, -7.0F, 2.0F, 1.0F, 3.0F, 0.0F, false);

		wing_left = new ModelRenderer(this);
		wing_left.setPos(-3.0F, 15.0F, -2.0F);
		wing_left.texOffs(30, 0).addBox(-1.0F, -1.0F, 0.0F, 1.0F, 5.0F, 9.0F, 0.0F, false);
		wing_left.texOffs(28, 28).addBox(-1.0F, 1.0F, 9.0F, 1.0F, 3.0F, 3.0F, 0.0F, false);

		wing_right = new ModelRenderer(this);
		wing_right.setPos(3.0F, 15.0F, -2.0F);
		wing_right.texOffs(0, 14).addBox(0.0F, -1.0F, 0.0F, 1.0F, 5.0F, 9.0F, 0.0F, false);
		wing_right.texOffs(36, 28).addBox(0.0F, 1.0F, 9.0F, 1.0F, 3.0F, 3.0F, 0.0F, false);

		tail = new ModelRenderer(this);
		tail.setPos(0.0F, 17.0F, 5.0F);
		tail.texOffs(38, 14).addBox(-2.0F, 0.0F, 0.0F, 4.0F, 1.0F, 6.0F, 0.0F, false);
		tail.texOffs(0, 28).addBox(-1.0F, 1.0F, 1.0F, 2.0F, 1.0F, 6.0F, 0.0F, false);

		leg_left = new ModelRenderer(this);
		leg_left.setPos(-1.5F, 19.0F, -0.5F);
		leg_left.texOffs(44, 28).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F, 0.0F, false);
		leg_left.texOffs(0, 35).addBox(-1.5F, 4.0F, -2.5F, 3.0F, 1.0F, 3.0F, 0.0F, false);

		leg_right = new ModelRenderer(this);
		leg_right.setPos(1.5F, 19.0F, -0.5F);
		leg_right.texOffs(48, 28).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F, 0.0F, false);
		leg_right.texOffs(12, 35).addBox(-1.5F, 4.0F, -2.5F, 3.0F, 1.0F, 3.0F, 0.0F, false);
	}

	@Override
	public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
		// ============================================================
		// ANIMACION DEL CUERVO: ALETEO
		// ============================================================
		// Las alas estan plegadas en el modelo. Cuando el cuervo esta en el aire las
		// abrimos (1.2F, en radianes) y las subimos y bajamos con una curva seno.
		// ageInTicks es el tiempo que sigue corriendo, asi que el aleteo no se detiene.
		// El movimiento diagonal hacia arriba o abajo lo hace la logica de la entidad
		// (motionY / IA de vuelo); aqui solo se mueven las alas.
		if (!entity.isOnGround()) {
			// 0.9F = velocidad del aleteo, 0.6F = que tanto suben y bajan las alas
			float flap = MathHelper.sin(ageInTicks * 0.9F) * 0.6F;
			this.wing_left.zRot = 1.2F + flap;
			this.wing_right.zRot = -(1.2F + flap);
		} else {
			// En el suelo: alas plegadas pegadas al cuerpo
			this.wing_left.zRot = 0.0F;
			this.wing_right.zRot = 0.0F;
		}

		// Nota: wing_left esta del lado negativo de x y wing_right del positivo, por
		// eso llevan signos opuestos. Si las alas se cierran hacia el cuerpo en lugar
		// de abrirse, invierte el signo de las dos.
	}

	@Override
	public void renderToBuffer(MatrixStack matrixStack, IVertexBuilder buffer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		body.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		head.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		wing_left.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		wing_right.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		tail.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		leg_left.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		leg_right.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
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
