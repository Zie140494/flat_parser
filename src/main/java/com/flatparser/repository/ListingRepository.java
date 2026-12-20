package com.flatparser.repository;

import com.flatparser.model.Listing;
import com.flatparser.model.SourceSite;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface ListingRepository extends MongoRepository<Listing, String> {

    Optional<Listing> findBySourceAndExternalId(SourceSite source, String externalId);

    List<Listing> findByCityIgnoreCaseAndStreetIgnoreCaseAndPriceLessThanEqual(
            String city,
            String street,
            BigDecimal maxPrice
    );
}
