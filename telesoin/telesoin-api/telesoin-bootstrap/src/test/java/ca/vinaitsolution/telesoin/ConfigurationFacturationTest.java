package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-469 : une grille tarifaire désigne un service de l'établissement par son code ou par son code externe. */
@DisplayName("Services de l'établissement lus par une grille tarifaire (US-469)")
class ConfigurationFacturationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();

    private static ValeurDeReferentiel service(String code, String codeExterne) {
        return new ValeurDeReferentiel(new IdentifiantValeur(UUID.randomUUID()), ICI, "service-offert", code,
                new Libelles("Service " + code, "Service " + code), 1, true, null, new TreeMap<>(), codeExterne);
    }

    @Test
    @DisplayName("un service se trouve par son code et, s'il en a un, par son code externe; sinon par son code seul")
    void parCodeEtCodeExterne() {
        ValeurDeReferentiel aide = service("AIDE", "SAD-01");
        ValeurDeReferentiel soins = service("SOINS", null);
        ValeurDeReferentiel repit = service("REPIT", "   ");

        Map<String, IdentifiantValeur> parCode = ConfigurationFacturation.servicesParCode(List.of(aide, soins, repit));

        assertThat(parCode).containsOnly(Map.entry("AIDE", aide.id()), Map.entry("SAD-01", aide.id()),
                Map.entry("SOINS", soins.id()), Map.entry("REPIT", repit.id()));
    }
}
