package kg.savebite.api.catalog;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, UUID> {
    Page<Product> findByOrganizationIdAndArchivedFalse(UUID organizationId, Pageable pageable);

    boolean existsByOrganizationIdAndSku(UUID organizationId, String sku);
}
