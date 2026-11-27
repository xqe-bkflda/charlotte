package com.charlotte.android;

/** A single searchable platform. */
public abstract class Platform {

    public static final int GROUP_VIDEO = 0;
    public static final int GROUP_MUSIC = 1;
    public static final int GROUP_FORUM = 2;
    public static final int GROUP_OTHER = 3;

    public final String id;        // stable key, e.g. "bilibili"
    public final String label;     // display name
    public final String group;     // group display name
    public final int groupId;
    /** true when the platform can only be queried with a logged-in account. */
    public final boolean needsLogin;
    /** short note shown in Settings. */
    public final String note;

    protected Platform(String id, String label, int groupId, String group, boolean needsLogin, String note) {
        this.id = id; this.label = label; this.groupId = groupId;
        this.group = group; this.needsLogin = needsLogin; this.note = note;
    }

    /** Implementations return a markdown-ish plain-text result block. */
    public abstract String search(String keyword) throws Exception;

    /** Extra settings key/value pairs (non-secret), may be empty. */
    public String hint() { return note; }
}
