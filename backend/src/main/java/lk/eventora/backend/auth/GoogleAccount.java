package lk.eventora.backend.auth;

/** What we take from a verified Google ID token. */
record GoogleAccount(String sub, String email, String name) {
}
