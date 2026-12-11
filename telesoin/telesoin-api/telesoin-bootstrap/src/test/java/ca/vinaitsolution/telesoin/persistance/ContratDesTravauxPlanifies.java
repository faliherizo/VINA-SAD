package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.travaux.AnnonceDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.AvisDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.DepotFenetresDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.EnvironnementDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.FenetreDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.IssueDeLAvis;
import ca.vinaitsolution.telesoin.domain.travaux.NatureDeLAvis;
import ca.vinaitsolution.telesoin.domain.travaux.PlageDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.PorteeDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.RegistreDesAvisDeTravaux;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports {@link DepotFenetresDeTravaux} et {@link RegistreDesAvisDeTravaux} (ADR-0187, ADR-0229), joués
 * sur chaque SGBD. Les fenêtres sont communes à la plateforme : l'exploitation les écrit et les lit hors cloisonnement
 * (le fil de l'essai); une session d'établissement ne voit que celles de toute la plateforme et celles qui la nomment,
 * réduites à son établissement. Une fenêtre se relit telle qu'annoncée, ne s'annule qu'une fois; les avis s'ajoutent,
 * rangés par nature puis par rang.
 */
public interface ContratDesTravauxPlanifies extends BaseDuContratJpa {

    Instant ANNONCEE = Instant.parse("2026-11-01T12:00:00Z");

    /** Les fenêtres de l'application démarrée, appelées par l'exploitation, hors cloisonnement. */
    DepotFenetresDeTravaux depotDesFenetres();

    /** Le registre des avis de l'application démarrée, appelé par l'exploitation, hors cloisonnement. */
    RegistreDesAvisDeTravaux registreDesAvis();

    private static FenetreDeTravaux fenetre(int jour, boolean touteLaPlateforme, Set<IdentifiantEtablissement> portee) {
        Instant debut = ANNONCEE.plusSeconds(86_400L * jour);
        return FenetreDeTravaux.annoncer(UUID.randomUUID(), new AnnonceDeTravaux(EnvironnementDesTravaux.PRODUCTION,
                new PlageDeTravaux(debut, debut.plusSeconds(7_200)), new PorteeDesTravaux(touteLaPlateforme, portee),
                new AnnonceDeTravaux.Motif("Mise à niveau de la base", jour % 2 == 0 ? null : "Database upgrade"),
                new AnnonceDeTravaux.Regime(jour % 2 == 0, true)), new FenetreDeTravaux.Signature("exploitation", ANNONCEE));
    }

    private FenetreDeTravaux annoncee(int jour, boolean touteLaPlateforme, Set<IdentifiantEtablissement> portee) {
        FenetreDeTravaux fenetre = fenetre(jour, touteLaPlateforme, portee);
        depotDesFenetres().enregistrer(fenetre);
        return fenetre;
    }

    private List<UUID> vues(IdentifiantEtablissement depuis, Set<UUID> parmi) {
        return sous(depuis, () -> depotDesFenetres().toutes()).stream().map(FenetreDeTravaux::identifiant)
                .filter(parmi::contains).toList();
    }

    @Test
    @DisplayName("une fenêtre se relit telle qu'annoncée, une seule fois même enregistrée deux fois; toutes, la plus tardive d'abord")
    default void annonceEtLecture() {
        IdentifiantEtablissement a = etablissementNeuf();
        IdentifiantEtablissement b = etablissementNeuf();
        FenetreDeTravaux proche = annoncee(10, false, Set.of(a, b));
        FenetreDeTravaux lointaine = annoncee(11, true, Set.of());
        depotDesFenetres().enregistrer(proche);

        assertThat(depotDesFenetres().parIdentifiant(proche.identifiant())).contains(proche);
        assertThat(depotDesFenetres().parIdentifiant(lointaine.identifiant())).contains(lointaine);
        assertThat(depotDesFenetres().parIdentifiant(UUID.randomUUID())).isEmpty();
        assertThat(depotDesFenetres().toutes()).filteredOn(lue -> Set.of(proche.identifiant(),
                lointaine.identifiant()).contains(lue.identifiant())).containsExactly(lointaine, proche);
    }

    @Test
    @DisplayName("une fenêtre ne s'annule qu'une fois : la seconde annulation ne réécrit pas la première")
    default void annulationUnique() {
        FenetreDeTravaux fenetre = annoncee(12, true, Set.of());
        FenetreDeTravaux annulee = fenetre.annuler(new FenetreDeTravaux.Signature("exploitation",
                ANNONCEE.plusSeconds(3_600)));
        FenetreDeTravaux reannulee = fenetre.annuler(new FenetreDeTravaux.Signature("autre",
                ANNONCEE.plusSeconds(7_200)));

        depotDesFenetres().enregistrer(annulee);
        depotDesFenetres().enregistrer(reannulee);
        depotDesFenetres().enregistrer(fenetre);

        assertThat(depotDesFenetres().parIdentifiant(fenetre.identifiant())).contains(annulee);
    }

    @Test
    @DisplayName("une session ne voit que les fenêtres de toute la plateforme et celles qui nomment son établissement")
    default void porteeCloisonnee() {
        IdentifiantEtablissement a = etablissementNeuf();
        IdentifiantEtablissement b = etablissementNeuf();
        FenetreDeTravaux deAEtB = annoncee(13, false, Set.of(a, b));
        FenetreDeTravaux deB = annoncee(14, false, Set.of(b));
        FenetreDeTravaux plateforme = annoncee(15, true, Set.of());
        Set<UUID> miennes = Set.of(deAEtB.identifiant(), deB.identifiant(), plateforme.identifiant());

        assertThat(vues(a, miennes)).containsExactly(plateforme.identifiant(), deAEtB.identifiant());
        assertThat(sous(a, () -> depotDesFenetres().parIdentifiant(deAEtB.identifiant())).orElseThrow()
                .annonce().portee().etablissements()).containsExactly(a);
        assertThat(sous(a, () -> depotDesFenetres().parIdentifiant(deB.identifiant()))).isEmpty();
        assertThat(vues(etablissementNeuf(), miennes)).containsExactly(plateforme.identifiant());
    }

    @Test
    @DisplayName("les avis s'ajoutent rangés par nature puis par rang; chaque établissement ne lit que les siens")
    default void avis() {
        IdentifiantEtablissement a = etablissementNeuf();
        IdentifiantEtablissement b = etablissementNeuf();
        FenetreDeTravaux fenetre = annoncee(16, false, Set.of(a, b));
        Instant envoye = ANNONCEE.plusSeconds(60);
        AvisDeTravaux annonceA = new AvisDeTravaux(fenetre.identifiant(), a, "a@sante.quebec", NatureDeLAvis.ANNONCE,
                new AvisDeTravaux.Envoi(IssueDeLAvis.REMIS, envoye));
        AvisDeTravaux annonceB = new AvisDeTravaux(fenetre.identifiant(), b, null, NatureDeLAvis.ANNONCE,
                new AvisDeTravaux.Envoi(IssueDeLAvis.SANS_CONTACT, envoye));
        AvisDeTravaux annulationA = new AvisDeTravaux(fenetre.identifiant(), a, "a@sante.quebec",
                NatureDeLAvis.ANNULATION, new AvisDeTravaux.Envoi(IssueDeLAvis.NON_REMIS, envoye.plusSeconds(60)));
        AvisDeTravaux relanceA = new AvisDeTravaux(fenetre.identifiant(), a, "a@sante.quebec", NatureDeLAvis.ANNONCE,
                new AvisDeTravaux.Envoi(IssueDeLAvis.SANS_RELAIS, envoye.plusSeconds(120)));

        registreDesAvis().consigner(List.of(annulationA, annonceA, annonceB));
        registreDesAvis().consigner(List.of(relanceA));

        assertThat(registreDesAvis().de(fenetre.identifiant())).containsExactly(annonceA, annonceB, relanceA,
                annulationA);
        assertThat(sous(a, () -> registreDesAvis().de(fenetre.identifiant()))).containsExactly(annonceA, relanceA,
                annulationA);
        assertThat(registreDesAvis().de(UUID.randomUUID())).isEmpty();
    }
}
