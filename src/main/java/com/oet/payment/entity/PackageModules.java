package com.oet.payment.entity;

import com.oet.test.enums.SubTestType;

/** The OET modules a pricing package unlocks. */
public enum PackageModules {
    READING,
    LISTENING,
    BOTH;

    public boolean includes(SubTestType subTestType) {
        return switch (this) {
            case READING -> subTestType == SubTestType.READING;
            case LISTENING -> subTestType == SubTestType.LISTENING;
            case BOTH -> true;
        };
    }
}
