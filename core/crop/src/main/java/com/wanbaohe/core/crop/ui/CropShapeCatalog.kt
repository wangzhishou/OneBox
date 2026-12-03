/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.core.crop.ui

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.ui.graphics.Shape
import com.t8rin.imagetoolbox.core.resources.shapes.ArrowShape
import com.t8rin.imagetoolbox.core.resources.shapes.BookmarkShape
import com.t8rin.imagetoolbox.core.resources.shapes.BurgerShape
import com.t8rin.imagetoolbox.core.resources.shapes.CloverShape
import com.t8rin.imagetoolbox.core.resources.shapes.DropletShape
import com.t8rin.imagetoolbox.core.resources.shapes.EggShape
import com.t8rin.imagetoolbox.core.resources.shapes.ExplosionShape
import com.t8rin.imagetoolbox.core.resources.shapes.KotlinShape
import com.t8rin.imagetoolbox.core.resources.shapes.MapShape
import com.t8rin.imagetoolbox.core.resources.shapes.MaterialStarShape
import com.t8rin.imagetoolbox.core.resources.shapes.OctagonShape
import com.t8rin.imagetoolbox.core.resources.shapes.OvalShape
import com.t8rin.imagetoolbox.core.resources.shapes.PentagonShape
import com.t8rin.imagetoolbox.core.resources.shapes.PillShape
import com.t8rin.imagetoolbox.core.resources.shapes.ShieldShape
import com.t8rin.imagetoolbox.core.resources.shapes.ShurikenShape
import com.t8rin.imagetoolbox.core.resources.shapes.SimpleHeartShape
import com.t8rin.imagetoolbox.core.resources.shapes.SmallMaterialStarShape
import com.t8rin.imagetoolbox.core.resources.shapes.SquircleShape
import com.t8rin.imagetoolbox.core.settings.presentation.utils.toShape
import com.wanbaohe.core.crop.model.CropMaskSpec

internal object CropShapeCatalog {
    private val presets: Map<String, Shape> by lazy {
        buildMap {
            put("oval", OvalShape)
            put("squircle", SquircleShape)
            put("octagon", OctagonShape)
            put("pentagon", PentagonShape)
            put("clover", CloverShape)
            put("pill", PillShape)
            put("bookmark", BookmarkShape)
            put("burger", BurgerShape)
            put("shuriken", ShurikenShape)
            put("explosion", ExplosionShape)
            put("map", MapShape)
            put("material_star", MaterialStarShape)
            put("small_material_star", SmallMaterialStarShape)
            put("shield", ShieldShape)
            put("egg", EggShape)
            put("droplet", DropletShape)
            put("arrow", ArrowShape)
            put("kotlin", KotlinShape)
            put("heart", SimpleHeartShape)
            put("slanted", MaterialShapes.Slanted.toShape())
            put("arch", MaterialShapes.Arch.toShape())
            put("fan", MaterialShapes.Fan.toShape())
            put("material_arrow", MaterialShapes.Arrow.toShape())
            put("semi_circle", MaterialShapes.SemiCircle.toShape())
            put("material_oval", MaterialShapes.Oval.toShape())
            put("triangle", MaterialShapes.Triangle.toShape())
            put("diamond", MaterialShapes.Diamond.toShape())
            put("clam_shell", MaterialShapes.ClamShell.toShape())
            put("gem", MaterialShapes.Gem.toShape())
            put("sunny", MaterialShapes.Sunny.toShape())
            put("very_sunny", MaterialShapes.VerySunny.toShape())
            put("cookie_4", MaterialShapes.Cookie4Sided.toShape())
            put("cookie_6", MaterialShapes.Cookie6Sided.toShape())
            put("cookie_9", MaterialShapes.Cookie9Sided.toShape())
            put("cookie_12", MaterialShapes.Cookie12Sided.toShape())
            put("ghostish", MaterialShapes.Ghostish.toShape())
            put("clover_4", MaterialShapes.Clover4Leaf.toShape())
            put("clover_8", MaterialShapes.Clover8Leaf.toShape())
            put("burst", MaterialShapes.Burst.toShape())
            put("soft_burst", MaterialShapes.SoftBurst.toShape())
            put("boom", MaterialShapes.Boom.toShape())
            put("soft_boom", MaterialShapes.SoftBoom.toShape())
            put("flower", MaterialShapes.Flower.toShape())
            put("puffy", MaterialShapes.Puffy.toShape())
            put("puffy_diamond", MaterialShapes.PuffyDiamond.toShape())
            put("pixel_circle", MaterialShapes.PixelCircle.toShape())
            put("pixel_triangle", MaterialShapes.PixelTriangle.toShape())
            put("bun", MaterialShapes.Bun.toShape())
            put("material_heart", MaterialShapes.Heart.toShape())
        }
    }

    val ids: List<String> get() = presets.keys.toList()

    fun shape(id: String): Shape = requireNotNull(presets[id]) { "Unknown crop mask: $id" }
}

internal fun CropMaskSpec.composeShape(): Shape? = when (this) {
    CropMaskSpec.Rect -> null
    is CropMaskSpec.RoundedRect -> RoundedCornerShape(radiusPercent.coerceIn(0, 50))
    is CropMaskSpec.CutCorner -> CutCornerShape(radiusPercent.coerceIn(0, 50))
    is CropMaskSpec.PresetShape -> CropShapeCatalog.shape(id)
    is CropMaskSpec.ImageMask -> null
}
