package kg.savebite.api.organization;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import kg.savebite.api.auth.Role;
import kg.savebite.api.auth.UserAccount;
import kg.savebite.api.auth.UserRepository;
import kg.savebite.api.organization.OrganizationDtos.AddMemberRequest;
import kg.savebite.api.organization.OrganizationDtos.CreateLocationRequest;
import kg.savebite.api.organization.OrganizationDtos.CreateOrganizationRequest;
import kg.savebite.api.organization.OrganizationDtos.LocationDto;
import kg.savebite.api.organization.OrganizationDtos.MembershipDto;
import kg.savebite.api.organization.OrganizationDtos.OrganizationDto;
import kg.savebite.api.shared.ApiException;
import kg.savebite.api.shared.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrganizationService {
    private final OrganizationRepository organizations;
    private final MembershipRepository memberships;
    private final LocationRepository locations;
    private final UserRepository users;
    private final AccessGuard guard;
    private final Clock clock;

    public OrganizationService(OrganizationRepository organizations, MembershipRepository memberships,
                               LocationRepository locations, UserRepository users, AccessGuard guard, Clock clock) {
        this.organizations = organizations;
        this.memberships = memberships;
        this.locations = locations;
        this.users = users;
        this.guard = guard;
        this.clock = clock;
    }

    @Transactional
    public OrganizationDto create(CurrentUser user, CreateOrganizationRequest req) {
        if (user.role() != Role.BUSINESS_OWNER) {
            throw ApiException.forbidden();
        }
        Organization org = organizations.save(new Organization(UUID.randomUUID(), req.name().trim(), clock.instant()));
        memberships.save(new Membership(UUID.randomUUID(), user.id(), org.getId(), Role.BUSINESS_OWNER, clock.instant()));
        return new OrganizationDto(org.getId(), org.getName(), Role.BUSINESS_OWNER);
    }

    @Transactional(readOnly = true)
    public List<OrganizationDto> listMine(CurrentUser user) {
        var roles = memberships.findByUserId(user.id());
        return organizations.findAllForUser(user.id()).stream()
                .map(o -> new OrganizationDto(o.getId(), o.getName(), roles.stream()
                        .filter(m -> m.getOrganizationId().equals(o.getId()))
                        .findFirst().map(Membership::getRole).orElseThrow()))
                .toList();
    }

    @Transactional
    public LocationDto createLocation(CurrentUser user, UUID organizationId, CreateLocationRequest req) {
        guard.requireOrg(organizationId, user.id(), AccessGuard.MANAGE);
        String tz = req.timezone() == null || req.timezone().isBlank() ? "Asia/Bishkek" : req.timezone();
        try {
            ZoneId.of(tz);
        } catch (DateTimeException e) {
            throw ApiException.unprocessable("INVALID_TIMEZONE", "Unknown timezone");
        }
        Location location = new Location(UUID.randomUUID(), organizationId, req.name().trim(), req.address().trim(),
                req.latitude(), req.longitude(), tz, clock.instant());
        return LocationDto.from(locations.save(location));
    }

    @Transactional(readOnly = true)
    public List<LocationDto> listLocations(CurrentUser user, UUID organizationId) {
        guard.requireOrg(organizationId, user.id(), AccessGuard.OPERATE);
        return locations.findByOrganizationIdOrderByName(organizationId).stream().map(LocationDto::from).toList();
    }

    @Transactional
    public MembershipDto addMember(CurrentUser user, UUID organizationId, AddMemberRequest req) {
        guard.requireOrg(organizationId, user.id(), AccessGuard.OWNER);
        UserAccount member = users.findByEmailIgnoreCase(req.email())
                .orElseThrow(() -> ApiException.notFound("User"));
        if (memberships.findByUserIdAndOrganizationId(member.getId(), organizationId).isPresent()) {
            throw ApiException.conflict("ALREADY_MEMBER", "User is already a member");
        }
        Role role = Role.valueOf(req.role().name());
        memberships.save(new Membership(UUID.randomUUID(), member.getId(), organizationId, role, clock.instant()));
        return new MembershipDto(member.getId(), organizationId, role);
    }
}
