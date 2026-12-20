package kg.savebite.api.organization;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import kg.savebite.api.auth.Role;

public final class OrganizationDtos {
    private OrganizationDtos() {}

    public record CreateOrganizationRequest(@NotBlank @Size(min = 2, max = 120) String name) {}

    public record OrganizationDto(UUID id, String name, Role myRole) {}

    public record CreateLocationRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Size(max = 255) String address,
            @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
            @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
            @Size(max = 64) String timezone) {}

    public record LocationDto(UUID id, UUID organizationId, String name, String address,
                              double latitude, double longitude, String timezone) {
        static LocationDto from(Location l) {
            return new LocationDto(l.getId(), l.getOrganizationId(), l.getName(), l.getAddress(),
                    l.getLatitude(), l.getLongitude(), l.getTimezone());
        }
    }

    public enum MemberRole { BUSINESS_MANAGER, STAFF }

    public record AddMemberRequest(@NotBlank @Email String email, @NotNull MemberRole role) {}

    public record MembershipDto(UUID userId, UUID organizationId, Role role) {}
}
