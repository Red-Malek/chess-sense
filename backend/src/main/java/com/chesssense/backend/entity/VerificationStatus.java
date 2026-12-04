package com.chesssense.backend.entity;

/** How far a position's reference data has been checked. */
public enum VerificationStatus {
    /** Not checked: a candidate only. */
    UNVERIFIED,
    /** Engine analysis recorded with fixed settings and consistent with the reference verdict. */
    ENGINE_CHECKED,
    /** Additionally approved by a human reviewer. */
    HUMAN_APPROVED
}
