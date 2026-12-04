package com.dmzcpmcompat.dmzcpm;

import com.tom.cpm.shared.model.PartValues;
import com.tom.cpm.shared.model.PlayerModelParts;
import com.tom.cpm.shared.model.RenderedCube;
import com.tom.cpm.shared.model.SkinType;
import com.tom.cpm.shared.model.render.VanillaModelPart;

public enum ChouShiyokenArmPart implements VanillaModelPart {
    RIGHT("dmzcpm_chou_shiyoken_right_arm", Integer.MIN_VALUE + 101),
    LEFT("dmzcpm_chou_shiyoken_left_arm", Integer.MIN_VALUE + 102);

    private final String name;
    private final int id;

    ChouShiyokenArmPart(String name, int id) {
        this.name = name;
        this.id = id;
    }

    @Override
    public int getId(RenderedCube element) {
        return id;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public PartValues getDefaultSize(SkinType skinType) {
        return PlayerModelParts.BODY.getDefaultSize(skinType);
    }

    @Override
    public VanillaModelPart getCopyFrom() {
        return PlayerModelParts.BODY;
    }
}