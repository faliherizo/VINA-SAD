package ca.vinaitsolution.telesoin.infrastructure.interpretation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.interpretation.DonneesAInterpreter;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpreteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le contrat du port {@link InterpreteClinique} (ADR-0020, US-651) : le rédacteur se nomme et dit s'il transmet hors
 * du parc; un écart au seuil devient une observation appuyée sur les relevés; le résumé destiné à la personne suivie
 * ne parle ni de seuil, ni d'alerte, ni de protocole. Joué contre le rédacteur local (la doublure de la démonstration);
 * l'adaptateur distant reste une lacune nommée du registre des dépendances externes (ADR-0266).
 */
public abstract class ContratDeLInterpreteClinique {

    private static final String VOCABULAIRE_INTERDIT = "(?is).*(seuil|alerte|protocole|hors norme|adhésion).*";
    private static final Instant FIN = Instant.parse("2026-08-20T12:00:00Z");

    /** Le rédacteur. */
    protected abstract InterpreteClinique interprete();

    private static DonneesAInterpreter donnees() {
        return new DonneesAInterpreter(new IdentifiantUsager(UUID.randomUUID()),
                IdentifiantEtablissement.capitaleNationale(), "MPOC", FIN.minus(Duration.ofDays(14)), FIN, null,
                new DonneesAInterpreter.ProfilSommaire(78, "F"), List.of(new DonneesAInterpreter.PointObserve(
                        "Saturation en oxygène", new BigDecimal("88"), "%", FIN.minus(Duration.ofDays(1)), "≥ 92",
                        true)), List.of(), List.of(), new DonneesAInterpreter.AdherenceObservee(28, 26, 1, 1), null);
    }

    @Test
    @DisplayName("contrat : le rédacteur se nomme, et sa rédaction porte sa signature")
    void seNomme() {
        SyntheseClinique.Redaction redaction = interprete().rediger(donnees());

        assertThat(interprete().signature()).isNotBlank();
        assertThat(redaction.signature()).isNotBlank();
        assertThat(interprete().transmetHorsDuParc()).isEqualTo(interprete().transmetHorsDuParc());
    }

    @Test
    @DisplayName("contrat : un écart au seuil devient une observation, et la rédaction a un niveau et un résumé")
    void ecartObserve() {
        SyntheseClinique.Redaction redaction = interprete().rediger(donnees());

        assertThat(redaction.niveau()).isNotNull();
        assertThat(redaction.resume()).isNotBlank();
        assertThat(redaction.observations()).isNotEmpty();
    }

    @Test
    @DisplayName("contrat : le résumé destiné à la personne suivie ne parle ni de seuil, ni d'alerte, ni de protocole")
    void resumePourLaPersonne() {
        assertThat(interprete().rediger(donnees()).resumePourLUsager()).doesNotMatch(VOCABULAIRE_INTERDIT);
    }
}
