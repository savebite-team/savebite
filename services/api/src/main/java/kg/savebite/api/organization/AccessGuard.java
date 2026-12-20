package kg.savebite.api.organization;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import kg.savebite.api.auth.Role;
import kg.savebite.api.shared.ApiException;
import org.springframework.stereotype.Component;

/**
 * Серверная проверка доступа к ресурсам организации.
 * Каждый запрос к данным бизнеса проходит здесь: членство и роль берутся из БД, а не от клиента.
 */
@Component
public class AccessGuard {
    public static final Set<Role> MANAGE = EnumSet.of(Role.BUSINESS_OWNER, Role.BUSINESS_MANAGER);
    public static final Set<Role> OPERATE = EnumSet.of(Role.BUSINESS_OWNER, Role.BUSINESS_MANAGER, Role.STAFF);
    public static final Set<Role> OWNER = EnumSet.of(Role.BUSINESS_OWNER);

    private final MembershipRepository memberships;
    private final LocationRepository locations;

    public AccessGuard(MembershipRepository memberships, LocationRepository locations) {
        this.memberships = memberships;
        this.locations = locations;
    }

    public Membership requireOrg(UUID organizationId, UUID userId, Set<Role> allowed) {
        Membership m = memberships.findByUserIdAndOrganizationId(userId, organizationId)
                .orElseThrow(ApiException::forbidden);
        if (!allowed.contains(m.getRole())) {
            throw ApiException.forbidden();
        }
        return m;
    }

    public Location requireLocation(UUID locationId, UUID userId, Set<Role> allowed) {
        Location location = locations.findById(locationId).orElseThrow(() -> ApiException.notFound("Location"));
        requireOrg(location.getOrganizationId(), userId, allowed);
        return location;
    }
}
