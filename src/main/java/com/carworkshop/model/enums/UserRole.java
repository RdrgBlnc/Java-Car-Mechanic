package com.carworkshop.model.enums;

/** The roles of the people who use the system. */
public enum UserRole {
    /** Service advisor: registers customers and vehicles, books appointments. */
    RECEPTIONIST,
    /** Works on repair jobs of their own specialty. */
    MECHANIC,
    /** Manages spare-parts stock. */
    PARTS_MANAGER,
    /** Reviews costs, records payments, calculates mechanic pay. */
    FINANCE,
    /** Manages user accounts, roles and permissions. */
    ADMIN
}
