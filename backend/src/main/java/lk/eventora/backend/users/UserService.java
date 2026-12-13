package lk.eventora.backend.users;

import java.util.Locale;
import java.util.Optional;
import lk.eventora.backend.common.ConflictException;
import lk.eventora.backend.common.NotFoundException;
import lk.eventora.backend.users.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;

    @Transactional
    public User create(String email, String phone, String passwordHash, String fullName, Role role) {
        String normalised = normalise(email);
        if (userRepository.existsByEmail(normalised)) {
            throw new ConflictException("An account with this email already exists");
        }
        return userRepository.save(new User(normalised, phone, passwordHash, fullName, role));
    }

    @Transactional
    public User createWithGoogle(String email, String googleSub, String fullName, Role role) {
        return userRepository.save(User.withGoogle(normalise(email), googleSub, fullName, role));
    }

    public Optional<User> findByGoogleSub(String googleSub) {
        return userRepository.findByGoogleSub(googleSub);
    }

    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(normalise(email));
    }

    public User get(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
    }

    private static String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
