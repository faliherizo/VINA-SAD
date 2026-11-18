package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.interpretation.DepotSyntheses;
import ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation;
import ca.vinaitsolution.telesoin.domain.interpretation.Observation;
import ca.vinaitsolution.telesoin.domain.interpretation.PisteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.RevueProfessionnelle;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Synthèses d'aide à l'interprétation, sur PostgreSQL.
 *
 * <p>Ce qui est protégé : les pistes cliniques et la revue professionnelle survivent à
 * l'aller-retour, et statuer n'écrit <strong>que</strong> la revue — le texte rédigé reste celui
 * qu'a lu la personne qui l'a validé.
 */
@DisplayName("Synthèses cliniques sur PostgreSQL")
class DepotSynthesesSurPostgresTest extends SurPostgresReel {

    @Autowired
    private DepotSyntheses depot;
    @Autowired
    private DepotEpisodesSuivi episodes;

    private IdentifiantEtablissement etablissement;
    private ContexteAutorisation contexte;
    private final IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
    private final Instant t0 = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @BeforeEach
    void preparer() {
        etablissement = nouvelEtablissement();
        contexte = new ContexteAutorisation("inf.essai", etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    private SyntheseClinique synthese(RevueProfessionnelle revue) {
        return synthese(usager, revue);
    }

    private SyntheseClinique synthese(IdentifiantUsager pour, RevueProfessionnelle revue) {
        return new SyntheseClinique(UUID.randomUUID(), pour, etablissement,
                SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, t0,
                t0.minus(Duration.ofDays(3)), t0, 4, NiveauDePreoccupation.A_SURVEILLER,
                "Saturation en baisse sur trois jours.", "Vos mesures sont à surveiller.",
                List.of(new Observation("Saturation", "Baisse de 3 points", "4 mesures")),
                List.of(new PisteClinique("Exacerbation possible", "Baisse continue",
                                PisteClinique.Certitude.MODEREE, List.of("Toux", "Expectorations")),
                        new PisteClinique("Erreur de mesure", "Doigts froids",
                                PisteClinique.Certitude.FAIBLE, List.of("Température des mains"))),
                List.of(), "local-1", revue);
    }

    @Test
    @DisplayName("les pistes se relisent dans leur ordre, avec leurs éléments à vérifier")
    void pistesDansLOrdre() {
        SyntheseClinique enregistree = synthese(null);
        depot.enregistrer(enregistree);

        SyntheseClinique relue = depot.parIdentifiant(contexte, enregistree.identifiant()).orElseThrow();

        assertThat(relue.pistes()).extracting(PisteClinique::intitule)
                .containsExactly("Exacerbation possible", "Erreur de mesure");
        assertThat(relue.pistes().getFirst().elementsAVerifier())
                .containsExactly("Toux", "Expectorations");
        assertThat(relue.revueEventuelle()).isEmpty();
        assertThat(depot.enAttenteDeRevue(contexte, PorteeDeLecture.toutLEtablissement(), 10)).extracting(SyntheseClinique::identifiant)
                .contains(enregistree.identifiant());
    }

    @Test
    @DisplayName("une synthèse déjà revue se relit avec sa revue et quitte la file d'attente")
    void enregistreeAvecSaRevue() {
        RevueProfessionnelle revue = new RevueProfessionnelle("inf.tremblay",
                RevueProfessionnelle.Statut.CORRIGEE, "Seconde piste écartée.", t0);
        SyntheseClinique enregistree = synthese(revue);
        depot.enregistrer(enregistree);

        assertThat(depot.parIdentifiant(contexte, enregistree.identifiant()).orElseThrow()
                .revueEventuelle()).contains(revue);
        assertThat(depot.enAttenteDeRevue(contexte, PorteeDeLecture.toutLEtablissement(), 10)).extracting(SyntheseClinique::identifiant)
                .doesNotContain(enregistree.identifiant());
        assertThat(depot.parUsager(contexte, usager, 5)).hasSize(1);
    }

    @Test
    @DisplayName("statuer écrit la revue sans réécrire le texte rédigé")
    void statuerNeTouchePasAuTexte() {
        SyntheseClinique enregistree = synthese(null);
        depot.enregistrer(enregistree);
        RevueProfessionnelle revue = new RevueProfessionnelle("inf.tremblay",
                RevueProfessionnelle.Statut.VALIDEE, null, t0.plusSeconds(60));

        depot.statuer(enregistree.statuer(revue));

        SyntheseClinique relue = depot.parIdentifiant(contexte, enregistree.identifiant()).orElseThrow();
        assertThat(relue.revueEventuelle()).contains(revue);
        assertThat(relue.resume()).isEqualTo(enregistree.resume());
        assertThat(relue.pistes()).hasSize(2);
    }

    @Test
    @DisplayName("statuer une synthèse inconnue est refusé comme ressource introuvable")
    void statuerInconnue() {
        SyntheseClinique jamaisEnregistree = synthese(null).statuer(new RevueProfessionnelle(
                "inf.tremblay", RevueProfessionnelle.Statut.VALIDEE, null, t0));

        assertThatThrownBy(() -> depot.statuer(jamaisEnregistree))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("statuer sans revue est une erreur de programmation, pas une donnée à écrire")
    void statuerSansRevue() {
        SyntheseClinique enregistree = synthese(null);
        depot.enregistrer(enregistree);

        // Le @Repository traduit l'exception en erreur d'usage de l'API d'accès aux données.
        assertThatThrownBy(() -> depot.statuer(enregistree))
                .hasMessageContaining("sans revue");
    }

    /** Un usager suivi par cette équipe — ou sans équipe responsable — avec une synthèse à relire. */
    private UUID enAttentePour(IdentifiantEquipe equipe) {
        IdentifiantUsager suivi = new IdentifiantUsager(UUID.randomUUID());
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(suivi, etablissement, "MPOC-STD", 1, equipe),
                t0.minus(Duration.ofDays(5)), "pilote"));
        SyntheseClinique synthese = synthese(suivi, null);
        depot.enregistrer(synthese);
        return synthese.identifiant();
    }

    @Test
    @DisplayName("FONC-T01 — la file d'interprétation ne retient, dans la requête, que les usagers de ses équipes")
    void fileALaPorteeDEquipe() {
        IdentifiantEquipe est = new IdentifiantEquipe(UUID.randomUUID());
        IdentifiantEquipe ouest = new IdentifiantEquipe(UUID.randomUUID());
        UUID deLEst = enAttentePour(est);
        UUID deLOuest = enAttentePour(ouest);
        UUID sansEquipe = enAttentePour(null);
        SyntheseClinique sansSuivi = synthese(new IdentifiantUsager(UUID.randomUUID()), null);
        depot.enregistrer(sansSuivi);

        assertThat(depot.enAttenteDeRevue(contexte, PorteeDeLecture.equipes(Set.of(est)), 10))
                .extracting(SyntheseClinique::identifiant).containsExactly(deLEst);
        // La limite s'applique après la portée : une file d'une ligne rend celle de son équipe.
        assertThat(depot.enAttenteDeRevue(contexte, PorteeDeLecture.equipes(Set.of(est)), 1))
                .extracting(SyntheseClinique::identifiant).containsExactly(deLEst);
        assertThat(depot.enAttenteDeRevue(contexte, PorteeDeLecture.equipes(Set.of()), 10)).isEmpty();
        assertThat(depot.enAttenteDeRevue(contexte, PorteeDeLecture.toutLEtablissement(), 10))
                .extracting(SyntheseClinique::identifiant)
                .containsExactlyInAnyOrder(deLEst, deLOuest, sansEquipe, sansSuivi.identifiant());
    }

    @Test
    @DisplayName("une synthèse n'est pas lisible depuis un autre établissement")
    void cloisonnement() {
        SyntheseClinique enregistree = synthese(null);
        depot.enregistrer(enregistree);
        ContexteAutorisation autre = new ContexteAutorisation("x", nouvelEtablissement(), Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));

        assertThat(depot.parIdentifiant(autre, enregistree.identifiant())).isEmpty();
        assertThat(depot.parUsager(autre, usager, 5)).isEmpty();
    }
}
