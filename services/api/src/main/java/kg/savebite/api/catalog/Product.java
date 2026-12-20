package kg.savebite.api.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "products")
public class Product {
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String sku;

    private String category;

    private String composition;

    /** Заявленные партнёром аллергены, через запятую. Платформа не гарантирует их полноту. */
    @Column(nullable = false)
    private String allergens;

    @Column(name = "base_price_minor", nullable = false)
    private long basePriceMinor;

    @Column(name = "floor_price_minor", nullable = false)
    private long floorPriceMinor;

    @Column(name = "cost_price_minor", nullable = false)
    private long costPriceMinor;

    @Column(nullable = false)
    private boolean archived;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Product() {}

    public Product(UUID id, UUID organizationId, String name, String sku, String category, String composition,
                   List<String> allergens, long basePriceMinor, long floorPriceMinor, long costPriceMinor,
                   Instant createdAt) {
        this.id = id;
        this.organizationId = organizationId;
        this.name = name;
        this.sku = sku;
        this.category = category;
        this.composition = composition;
        this.allergens = allergens == null ? "" : String.join(",", allergens.stream().map(String::trim).toList());
        this.basePriceMinor = basePriceMinor;
        this.floorPriceMinor = floorPriceMinor;
        this.costPriceMinor = costPriceMinor;
        this.archived = false;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getOrganizationId() { return organizationId; }
    public String getName() { return name; }
    public String getSku() { return sku; }
    public String getCategory() { return category; }
    public String getComposition() { return composition; }
    public long getBasePriceMinor() { return basePriceMinor; }
    public long getFloorPriceMinor() { return floorPriceMinor; }
    public long getCostPriceMinor() { return costPriceMinor; }
    public boolean isArchived() { return archived; }

    public List<String> getAllergenList() {
        return allergens.isBlank() ? List.of() : Arrays.stream(allergens.split(",")).toList();
    }
}
