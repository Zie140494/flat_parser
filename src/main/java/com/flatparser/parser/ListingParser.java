package com.flatparser.parser;

import com.flatparser.model.ParsedListing;
import com.flatparser.model.SourceSite;

import java.util.List;

public interface ListingParser {

    SourceSite getSource();

    boolean isEnabled();

    List<ParsedListing> parse(SearchQuery query, PlaywrightBrowserService.BrowserSession session);
}
