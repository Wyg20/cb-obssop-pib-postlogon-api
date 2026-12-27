package com.hsbc.hbap.obssop.pib.postlogon.api.encoding;

import com.hsbc.hbap.obssop.pib.postlogon.api.util.ScrambleUtils;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Demo field encoding facade.
 * WARNING: Base64 and the deterministic scramble below are NOT security encryption.
 */
@Component
public class DemoFieldEncoder {

    private final ScrambleUtils scrambleUtils = new ScrambleUtils();

    public String scramble(String permNetId) {
        return scrambleUtils.scramble(permNetId);
    }

    public String encode(String value) {
        return scrambleUtils.base64(value);
    }

    /** HASE addressLine1: scramble, right-pad to 30 characters, then UTF-8 Base64. */
    public String addressLine1(String permNetId) {
        return scrambleUtils.encodeScrambledPadded(permNetId, 30);
    }

    public String consumerSuffOrPrefixType(boolean registrationIncomplete) {
        return scrambleUtils.base64(registrationIncomplete ? "Y" : "N");
    }

    public Map<String, String> encodedFields(String permNetId) {
        return Map.of(
                "externalId", scrambleUtils.base64("E" + permNetId),
                "permEidDisplay", scrambleUtils.scramble(permNetId) + "...",
                "warning", "Demo-only Base64/scramble encoding; not security encryption"
        );
    }
}
