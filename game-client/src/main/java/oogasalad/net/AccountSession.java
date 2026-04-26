package oogasalad.net;

import oogasalad.net.ApiModels.AuthResponse;
import oogasalad.net.ApiModels.MeResponse;

/**
 * Snapshot of who is signed in. When {@link #isGuest()} is true there is no server session;
 * profile and cloud saves are unavailable until the user signs in from the auth gate.
 *
 * @author Andrew Li
 */
public record AccountSession(
    boolean isGuest,
    String token,
    long userId,
    String email,
    String displayName,
    long chipBalance,
    String languageCode,
    String avatarId) {

  public static AccountSession guestSession() {
    return new AccountSession(true, null, -1L, null, null, 0L, "en", "default");
  }

  public static AccountSession fromAuthAndProfile(AuthResponse auth, MeResponse me) {
    return new AccountSession(
        false,
        auth.token(),
        me.userId(),
        me.email(),
        me.displayName(),
        me.chipBalance(),
        me.language(),
        me.avatarId());
  }

  public AccountSession withProfile(MeResponse me) {
    return new AccountSession(
        isGuest,
        token,
        me.userId(),
        me.email(),
        me.displayName(),
        me.chipBalance(),
        me.language(),
        me.avatarId());
  }
}
