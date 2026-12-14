package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.DepotFederationsCitoyennes;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.EchelleDeGarantie;
import ca.vinaitsolution.telesoin.domain.identite.FederationCitoyenne;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.identite.SujetInstitutionnel;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.net.URI;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des deux ports de l'identité numérique citoyenne (US-649, ADR-0264), exécuté contre chaque implémentation —
 * en mémoire, JPA sur PostgreSQL et sur SQL Server — pour qu'elles se substituent l'une à l'autre (LSP) : la
 * configuration se relit à l'identique et se remplace; une identité ou un compte ne se lie qu'une fois par émetteur;
 * rien ne franchit l'établissement.
 */
public abstract class ContratDeLIdentiteNumerique {

    private static final Instant LE = Instant.parse("2026-12-14T14:00:00Z");
    private static final String EMETTEUR = "https://id.vinaitsolution.com/realms/telesoin-citoyen";

    protected abstract DepotFederationsCitoyennes federations();

    protected abstract DepotLiaisonsALIdentiteNumerique liaisons();

    /** Un établissement neuf, inscrit, où les dépôts n'ont encore rien. */
    protected abstract IdentifiantEtablissement etablissement();

    private static FederationCitoyenne federation(IdentifiantEtablissement ici, String libelle, boolean active,
                                                  Instant le) {
        return FederationCitoyenne.declarer(new FederationCitoyenne.Declaration(ici, libelle, URI.create(EMETTEUR),
                        "telesoin-" + ici.code().toLowerCase(), new ReferenceDeSecret("env:TELESOIN_OIDC_CITOYEN"),
                        List.of("profile"), "AP-MCN-2026-01", active),
                new EchelleDeGarantie(List.of("urn:vina:sqin-simule:garantie:1", "urn:vina:sqin-simule:garantie:2")),
                "urn:vina:sqin-simule:garantie:2", "exploitant", le);
    }

    private static SujetInstitutionnel sujet(String valeur) {
        return new SujetInstitutionnel(EMETTEUR, valeur);
    }

    @Test
    @DisplayName("configuration : relue à l'identique, remplacée en place; seules les actives sont offertes")
    void configuration() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantEtablissement ailleurs = etablissement();
        assertThat(federations().de(ici)).isEmpty();

        FederationCitoyenne premiere = federation(ici, "Identité numérique (simulée)", false, LE);
        federations().enregistrer(premiere);
        assertThat(federations().de(ici)).contains(premiere);
        assertThat(federations().actives()).noneMatch(offerte -> offerte.etablissement().equals(ici));

        FederationCitoyenne remplacee = federation(ici, "SQIN — démonstration", true, LE.plus(1, ChronoUnit.HOURS));
        federations().enregistrer(remplacee);
        federations().enregistrer(federation(ailleurs, "Autre", true, LE));
        assertThat(federations().de(ici)).contains(remplacee);
        assertThat(federations().actives()).contains(remplacee)
                .anyMatch(offerte -> offerte.etablissement().equals(ailleurs));
    }

    @Test
    @DisplayName("liaison : retrouvée par l'identité et par le compte, dans son établissement seulement")
    void liaison() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantEtablissement ailleurs = etablissement();
        LiaisonALIdentiteNumerique liaison = new LiaisonALIdentiteNumerique(ici, sujet("Sujet-Casse-1"), "u7kq-3mpx-9w",
                LE);
        liaisons().lier(liaison);

        assertThat(liaisons().duSujet(ici, sujet("Sujet-Casse-1"))).contains(liaison);
        assertThat(liaisons().duCompte(ici, EMETTEUR, "u7kq-3mpx-9w")).contains(liaison);
        assertThat(liaisons().duSujet(ici, sujet("sujet-casse-1"))).as("le sujet est sensible à la casse").isEmpty();
        assertThat(liaisons().duSujet(ailleurs, sujet("Sujet-Casse-1"))).isEmpty();
        assertThat(liaisons().duCompte(ici, "https://autre.exemple", "u7kq-3mpx-9w")).isEmpty();

        // Une personne, deux établissements : une liaison par établissement.
        LiaisonALIdentiteNumerique autre = new LiaisonALIdentiteNumerique(ailleurs, sujet("Sujet-Casse-1"),
                "a2b3-c4d5-e6", LE);
        liaisons().lier(autre);
        assertThat(liaisons().duSujet(ailleurs, sujet("Sujet-Casse-1"))).contains(autre);
    }

    @Test
    @DisplayName("une identité n'ouvre qu'un compte, un compte n'a qu'une identité par émetteur")
    void unicite() {
        IdentifiantEtablissement ici = etablissement();
        liaisons().lier(new LiaisonALIdentiteNumerique(ici, sujet("sujet-a"), "compte-a", LE));

        assertThatThrownBy(() -> liaisons().lier(new LiaisonALIdentiteNumerique(ici, sujet("sujet-a"), "compte-b", LE)))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> liaisons().lier(new LiaisonALIdentiteNumerique(ici, sujet("sujet-b"), "compte-a", LE)))
                .isInstanceOf(RuntimeException.class);
        assertThat(liaisons().duSujet(ici, sujet("sujet-b"))).isEmpty();
    }
}
