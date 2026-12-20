package kg.savebite.api.organization;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import kg.savebite.api.organization.OrganizationDtos.AddMemberRequest;
import kg.savebite.api.organization.OrganizationDtos.CreateLocationRequest;
import kg.savebite.api.organization.OrganizationDtos.CreateOrganizationRequest;
import kg.savebite.api.organization.OrganizationDtos.LocationDto;
import kg.savebite.api.organization.OrganizationDtos.MembershipDto;
import kg.savebite.api.organization.OrganizationDtos.OrganizationDto;
import kg.savebite.api.shared.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizations")
public class OrganizationController {
    private final OrganizationService service;

    public OrganizationController(OrganizationService service) {
        this.service = service;
    }

    @GetMapping
    public List<OrganizationDto> listMine() {
        return service.listMine(CurrentUser.get());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrganizationDto create(@Valid @RequestBody CreateOrganizationRequest request) {
        return service.create(CurrentUser.get(), request);
    }

    @GetMapping("/{organizationId}/locations")
    public List<LocationDto> listLocations(@PathVariable UUID organizationId) {
        return service.listLocations(CurrentUser.get(), organizationId);
    }

    @PostMapping("/{organizationId}/locations")
    @ResponseStatus(HttpStatus.CREATED)
    public LocationDto createLocation(@PathVariable UUID organizationId,
                                      @Valid @RequestBody CreateLocationRequest request) {
        return service.createLocation(CurrentUser.get(), organizationId, request);
    }

    @PostMapping("/{organizationId}/memberships")
    @ResponseStatus(HttpStatus.CREATED)
    public MembershipDto addMember(@PathVariable UUID organizationId, @Valid @RequestBody AddMemberRequest request) {
        return service.addMember(CurrentUser.get(), organizationId, request);
    }
}
