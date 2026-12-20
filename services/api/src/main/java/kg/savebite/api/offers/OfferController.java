package kg.savebite.api.offers;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import kg.savebite.api.offers.OfferDtos.CreateOfferRequest;
import kg.savebite.api.offers.OfferDtos.OfferDto;
import kg.savebite.api.offers.OfferDtos.PublicOfferDto;
import kg.savebite.api.shared.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class OfferController {
    private final OfferService service;

    public OfferController(OfferService service) {
        this.service = service;
    }

    @GetMapping("/offers")
    public List<PublicOfferDto> feed(@RequestParam(required = false) Double lat,
                                     @RequestParam(required = false) Double lng,
                                     @RequestParam(defaultValue = "10") double radiusKm) {
        return service.publicFeed(lat, lng, radiusKm);
    }

    @GetMapping("/locations/{locationId}/offers")
    public List<OfferDto> listForLocation(@PathVariable UUID locationId) {
        return service.listForLocation(CurrentUser.get(), locationId);
    }

    @PostMapping("/locations/{locationId}/offers")
    @ResponseStatus(HttpStatus.CREATED)
    public OfferDto create(@PathVariable UUID locationId, @Valid @RequestBody CreateOfferRequest request) {
        return service.create(CurrentUser.get(), locationId, request);
    }

    @PostMapping("/offers/{offerId}/pause")
    public OfferDto pause(@PathVariable UUID offerId) {
        return service.pause(CurrentUser.get(), offerId);
    }
}
