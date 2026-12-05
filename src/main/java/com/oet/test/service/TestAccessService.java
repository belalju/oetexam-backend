package com.oet.test.service;

import com.oet.common.exception.PackageAccessException;
import com.oet.payment.entity.PackageModules;
import com.oet.test.entity.OetTest;
import com.oet.test.enums.SubTestType;
import com.oet.test.repository.TestRepository;
import com.oet.user.entity.User;
import com.oet.user.entity.UserRole;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * Decides which published tests an applicant can access.
 * A package grants its first {@code noOfAllowedTest} published paid (non-free) tests in each module it
 * includes (Reading, Listening or both), oldest first, so the set does not shift when new tests are
 * published. Applicants who have never bought a package get only the free tests; once they buy one,
 * free tests are hidden for good, even after the package expires. Admins are unrestricted.
 */
@Service
@RequiredArgsConstructor
public class TestAccessService {

    private final TestRepository testRepository;
    private final Clock clock;

    public boolean isUnrestricted(User user) {
        return user.getRole() == UserRole.ADMIN;
    }

    /**
     * Ids of the published tests the user can access: the active package's paid tests, the free tests
     * if the user has never purchased, otherwise none. {@code subTestType} null means every module.
     * Not meaningful for unrestricted users — check {@link #isUnrestricted(User)} first.
     */
    @Transactional(readOnly = true)
    public List<Long> accessibleTestIds(User user, SubTestType subTestType) {
        if (!hasActivePackage(user)) {
            return hasEverPurchased(user) ? List.of() : testRepository.findFreePublishedIds(subTestType);
        }
        PackageModules included = includedModules(user);
        List<SubTestType> modules = (subTestType == null ? Arrays.asList(SubTestType.values()) : List.of(subTestType))
                .stream()
                .filter(included::includes)
                .toList();
        Pageable limit = Pageable.ofSize(user.getNoOfAllowedTest());
        return modules.stream()
                .flatMap(module -> testRepository.findPaidPublishedIdsInPublishOrder(module, limit).stream())
                .toList();
    }

    @Transactional(readOnly = true)
    public void assertCanAccess(User user, OetTest test) {
        if (isUnrestricted(user)) {
            return;
        }
        if (!hasActivePackage(user)) {
            if (test.isFree() && test.isPublished() && !hasEverPurchased(user)) {
                return;
            }
            throw new PackageAccessException("An active package is required to access tests");
        }
        if (!accessibleTestIds(user, test.getSubTestType()).contains(test.getId())) {
            throw new PackageAccessException("This test is not included in your package");
        }
    }

    // Snapshots taken before modules existed are null; those packages covered both modules.
    private static PackageModules includedModules(User user) {
        return user.getPackageModules() == null ? PackageModules.BOTH : user.getPackageModules();
    }

    // paymentDateTime is set once a payment is validated and never cleared.
    private static boolean hasEverPurchased(User user) {
        return user.getPaymentDateTime() != null;
    }

    private boolean hasActivePackage(User user) {
        return user.getNoOfAllowedTest() != null
                && user.getNoOfAllowedTest() > 0
                && user.getPackageExpirationDate() != null
                && user.getPackageExpirationDate().isAfter(LocalDateTime.now(clock));
    }
}
