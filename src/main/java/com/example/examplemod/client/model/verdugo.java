

package com.example.examplemod.client.model;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.entity.model.EntityModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

public class verdugo<T extends Entity> extends EntityModel<T> {
	private final ModelRenderer body;
	private final ModelRenderer head;
	private final ModelRenderer arm_right;
	private final ModelRenderer weapon;
	private final ModelRenderer arm_left;
	private final ModelRenderer robe;
	private final ModelRenderer ash;

	public verdugo() {
		texWidth = 128;
		texHeight = 128;

		body = new ModelRenderer(this);
		body.setPos(0.0F, 3.0F, 0.0F);
		body.texOffs(64, 0).addBox(-4.0F, -10.0F, -2.0F, 8.0F, 10.0F, 4.0F, 0.0F, false);
		body.texOffs(0, 58).addBox(-5.0F, 0.0F, -3.0F, 10.0F, 1.0F, 6.0F, 0.0F, false);
		body.texOffs(44, 48).addBox(-6.0F, -12.0F, -3.0F, 12.0F, 3.0F, 6.0F, 0.0F, false);

		head = new ModelRenderer(this);
		head.setPos(0.0F, -8.0F, 0.0F);
		head.texOffs(8, 0).addBox(-5.0F, -10.0F, -5.0F, 10.0F, 10.0F, 10.0F, 0.0F, false);
		head.texOffs(110, 0).addBox(-2.0F, -9.0F, 5.0F, 4.0F, 7.0F, 3.0F, 0.0F, false);

		arm_right = new ModelRenderer(this);
		arm_right.setPos(6.0F, -6.0F, 0.0F);
		arm_right.texOffs(88, 0).addBox(-2.0F, -1.0F, -2.0F, 4.0F, 9.0F, 4.0F, 0.0F, false);
		arm_right.texOffs(0, 48).addBox(-2.0F, 4.0F, -8.0F, 4.0F, 4.0F, 6.0F, 0.0F, false);
		arm_right.texOffs(32, 58).addBox(-2.0F, 4.0F, -11.0F, 4.0F, 4.0F, 3.0F, 0.0F, false);

		weapon = new ModelRenderer(this);
		weapon.setPos(0.0F, 6.0F, -9.0F);
		arm_right.addChild(weapon);
		weapon.texOffs(0, 0).addBox(-1.0F, -30.0F, -1.0F, 2.0F, 46.0F, 2.0F, 0.0F, false);
		weapon.texOffs(80, 48).addBox(1.0F, -32.0F, -1.0F, 5.0F, 8.0F, 1.0F, 0.0F, false);
		weapon.texOffs(104, 0).addBox(6.0F, -34.0F, -1.0F, 2.0F, 12.0F, 1.0F, 0.0F, false);
		weapon.texOffs(46, 58).addBox(-1.0F, -36.0F, -1.0F, 1.0F, 6.0F, 1.0F, 0.0F, false);
		weapon.texOffs(88, 58).addBox(-4.0F, -28.0F, -1.0F, 3.0F, 3.0F, 1.0F, 0.0F, false);

		arm_left = new ModelRenderer(this);
		arm_left.setPos(-6.0F, -6.0F, 0.0F);
		arm_left.texOffs(48, 0).addBox(-2.0F, -1.0F, -2.0F, 4.0F, 12.0F, 4.0F, 0.0F, false);
		arm_left.texOffs(50, 58).addBox(-2.0F, 11.0F, -2.0F, 4.0F, 3.0F, 4.0F, 0.0F, false);

		robe = new ModelRenderer(this);
		robe.setPos(0.0F, 4.0F, 0.0F);
		robe.texOffs(20, 48).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 6.0F, 4.0F, 0.0F, false);
		robe.texOffs(102, 48).addBox(-3.0F, 6.0F, -2.0F, 6.0F, 4.0F, 4.0F, 0.0F, false);
		robe.texOffs(66, 58).addBox(1.0F, 10.0F, -2.0F, 2.0F, 4.0F, 3.0F, 0.0F, false);
		robe.texOffs(92, 48).addBox(-1.0F, 10.0F, -1.0F, 2.0F, 6.0F, 3.0F, 0.0F, false);
		robe.texOffs(76, 58).addBox(-3.0F, 10.0F, -2.0F, 2.0F, 3.0F, 4.0F, 0.0F, false);

		ash = new ModelRenderer(this);
		ash.setPos(0.0F, 21.0F, 0.0F);
		ash.texOffs(96, 58).addBox(2.0F, -1.0F, -3.0F, 2.0F, 2.0F, 2.0F, 0.0F, false);
		ash.texOffs(104, 58).addBox(-4.0F, 1.0F, 1.0F, 2.0F, 2.0F, 2.0F, 0.0F, false);
		ash.texOffs(112, 58).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 2.0F, 2.0F, 0.0F, false);
		ash.texOffs(120, 58).addBox(-5.0F, -2.0F, -2.0F, 2.0F, 2.0F, 2.0F, 0.0F, false);
		ash.texOffs(0, 65).addBox(3.0F, 1.0F, 2.0F, 2.0F, 2.0F, 2.0F, 0.0F, false);
	}

	@Override
	public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
		// ============================================================
		// ANIMACION DEL VERDUGO: GOLPE CON EL HACHA
		// ============================================================
		// attackTime vale 0 cuando el verdugo esta quieto y sube de 0 a 1 durante
		// el ataque. Lo llena el juego solo; la entidad unicamente tiene que llamar
		// a swing(Hand.MAIN_HAND) al atacar (la IA de ataque cuerpo a cuerpo de
		// vanilla, MeleeAttackGoal, ya lo hace).
		// sin(attackTime * PI) dibuja una "campana": 0 -> 1 -> 0, o sea, va y regresa.
		float s = MathHelper.sin(this.attackTime * (float) Math.PI);

		// 1) EMPUJON: el brazo que sostiene el hacha avanza hacia enfrente y regresa.
		//    En el modelo, z negativo = enfrente. 6.0F son los pixeles que avanza
		//    (16 pixeles = 1 bloque). Subelo o bajalo al gusto.
		this.arm_right.z = -s * 6.0F;

		// 2) HACHAZO: ademas, la punta del hacha se inclina hacia enfrente.
		//    El valor esta en radianes (1.0F son unos 57 grados).
		//    Borra esta linea si solo quieres el empujon.
		this.weapon.xRot = s * 1.0F;

		// Si algo se mueve al reves, invierte el signo de esa linea.
	}

	@Override
	public void renderToBuffer(MatrixStack matrixStack, IVertexBuilder buffer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		body.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		head.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		arm_right.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		arm_left.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		robe.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		ash.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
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
