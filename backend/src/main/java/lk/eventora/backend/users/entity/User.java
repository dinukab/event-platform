package lk.eventora.backend.users.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.EnumSet;
import java.util.Set;
import lk.eventora.backend.common.BaseEntity;
import lk.eventora.backend.users.Role;
import lk.eventora.backend.users.UserStatus;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseEntity {

    @Column(nullable = false, unique = true)
    private String email;

    private String phone;

    /** Null for accounts that sign in with Google only. */
    private String passwordHash;

    /** Google's permanent id for the account (the "sub" claim). */
    @Column(unique = true)
    private String googleSub;

    @Column(nullable = false)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserStatus status = UserStatus.ACTIVE;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private Set<Role> roles = EnumSet.noneOf(Role.class);

    public User(String email, String phone, String passwordHash, String fullName, Role role) {
        this.email = email;
        this.phone = phone;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.roles.add(role);
    }

    public static User withGoogle(String email, String googleSub, String fullName, Role role) {
        User user = new User(email, null, null, fullName, role);
        user.googleSub = googleSub;
        return user;
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }
}
