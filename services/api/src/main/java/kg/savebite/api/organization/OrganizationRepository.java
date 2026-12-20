package kg.savebite.api.organization;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OrganizationRepository extends JpaRepository<Organization, UUID> {
    @Query("select o from Organization o where o.id in (select m.organizationId from Membership m where m.userId = :userId) order by o.name")
    List<Organization> findAllForUser(UUID userId);
}
