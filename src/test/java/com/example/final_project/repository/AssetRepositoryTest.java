package com.example.final_project.repository;

import com.example.final_project.PostgresTestBase;
import com.example.final_project.model.Asset;
import com.example.final_project.model.dto.request.AssetRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Smoke test for the native SQL in {@link AssetRepository}. It is not about asset
 * behaviour as such - it is there so a typo in a query fails the build instead
 * of reaching the deployed container.
 *
 * <p>{@code @DataJpaTest} runs each test in a transaction that is rolled back.
 */
@Tag("db")
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE) // use the Testcontainers PostgreSQL
@ActiveProfiles("test")
class AssetRepositoryTest {

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        PostgresTestBase.registerDatasource(registry);
    }

    @Autowired
    private AssetRepository assetRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Integer orgId;

    @BeforeEach
    void createOrganization() {
        orgId = jdbcTemplate.queryForObject(
                "INSERT INTO organization (org_name, code) VALUES ('Test Org', 'TST01') RETURNING org_id",
                Integer.class);
    }

    @Test
    void insertsAnAssetAndReadsItBack() {
        Asset inserted = assetRepository.insertAsset(new AssetRequest("Plastic Chair", 25f, "pcs"), orgId);

        assertThat(inserted.getAssetId()).isPositive();
        assertThat(inserted.getAssetName()).isEqualTo("Plastic Chair");
        assertThat(inserted.getQty()).isEqualTo(25f);
        assertThat(inserted.getCreatedAt()).isNotNull(); // filled by the database default
        assertThat(assetRepository.findAssetById(inserted.getAssetId(), orgId)).isNotNull();
    }

    @Test
    void searchByNameIsCaseInsensitive() {
        assetRepository.insertAsset(new AssetRequest("Plastic Chair", 25f, "pcs"), orgId);
        assetRepository.insertAsset(new AssetRequest("Round Table", 10f, "pcs"), orgId);

        // ILIKE + CONCAT is PostgreSQL-specific and easy to break when edited.
        List<Asset> found = assetRepository.getAllAssetsByName("plastic", 0, 10, orgId);

        assertThat(found).extracting(Asset::getAssetName).containsExactly("Plastic Chair");
        assertThat(assetRepository.getTotalAssetRecordsFromSearch("plastic", orgId)).isEqualTo(1);
        assertThat(assetRepository.getTotalAssetRecords(orgId)).isEqualTo(2);
    }

    @Test
    void updatesAndDeletesWithinTheOrganization() {
        Asset inserted = assetRepository.insertAsset(new AssetRequest("Plastic Chair", 25f, "pcs"), orgId);

        Asset updated = assetRepository.updateAsset(inserted.getAssetId(), new AssetRequest("Chair", 30f, "box"), orgId);
        assertThat(updated.getAssetName()).isEqualTo("Chair");
        assertThat(updated.getQty()).isEqualTo(30f);

        assetRepository.deleteAssetById(inserted.getAssetId(), orgId);
        assertThat(assetRepository.findAssetById(inserted.getAssetId(), orgId)).isNull();
    }

    @Test
    void doesNotLeakAssetsAcrossOrganizations() {
        Integer otherOrgId = jdbcTemplate.queryForObject(
                "INSERT INTO organization (org_name, code) VALUES ('Other Org', 'TST02') RETURNING org_id",
                Integer.class);
        assetRepository.insertAsset(new AssetRequest("Plastic Chair", 25f, "pcs"), orgId);

        assertThat(assetRepository.findAllAssets(0, 10, otherOrgId)).isEmpty();
    }
}
