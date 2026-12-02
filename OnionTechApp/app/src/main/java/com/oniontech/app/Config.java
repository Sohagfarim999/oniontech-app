package com.oniontech.app;

/**
 * অ্যাপের সব সেটিং এক জায়গায়। কিছু বদলাতে চাইলে শুধু এখানেই বদলান।
 */
final class Config {
    private Config() {}

    /** আপনার ওয়েবসাইট */
    static final String BASE_URL = "https://oniontech.lovable.app";
    static final String HOST = "oniontech.lovable.app";

    /** এডমিন প্যানেলের ঠিকানা (ওয়েবসাইটে যেটা আছে) */
    static final String ADMIN_PATH = "/admin";

    /** বটম মেনুর পেজগুলো */
    static final String PATH_HOME = "/";
    static final String PATH_SHOP = "/shop";
    static final String PATH_CART = "/cart";
    static final String PATH_TRACK = "/track";
    static final String PATH_ADVISOR = "/advisor";
    static final String PATH_BLOG = "/blog";
    static final String PATH_CONTACT = "/contact";

    /** যোগাযোগ */
    static final String PHONE = "01304764089";
    static final String WHATSAPP = "8801304764089"; // দেশের কোড সহ, + ছাড়া
    static final String EMAIL = "sohagfarim@gmail.com";

    /** "আরও" মেনুর নিচে ভার্সন লেখায় এতবার ট্যাপ করলে এডমিন অপশন চালু হবে */
    static final int ADMIN_UNLOCK_TAPS = 5;
}
