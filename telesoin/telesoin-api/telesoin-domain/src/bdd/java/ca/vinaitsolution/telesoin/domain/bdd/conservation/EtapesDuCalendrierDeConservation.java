package ca.vinaitsolution.telesoin.domain.bdd.conservation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.conservation.ActeDeGel;
import ca.vinaitsolution.telesoin.domain.conservation.CalendrierDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.CategorieDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DureeDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ElementDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.EpurationApprouvee;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDeLUsager;
import ca.vinaitsolution.telesoin.domain.conservation.GelDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ObjetConserve;
import ca.vinaitsolution.telesoin.domain.conservation.PointDeDepart;
import ca.vinaitsolution.telesoin.domain.conservation.PropositionDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.RegleDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.Reperage;
import ca.vinaitsolution.telesoin.domain.conservation.RepereurDEcheances;
import ca.vinaitsolution.telesoin.domain.conservation.SituationDeLaConservation;
import ca.vinaitsolution.telesoin.domain.conservation.TermesDeLaRegle;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Étapes de « Calendrier de conservation, gel et repérage de l'échu » (lot TI 9, CE-01 à CE-15).
 *
 * <p>Jour et instants fixes : le domaine reçoit le temps, il ne le lit pas.
 */
public class EtapesDuCalendrierDeConservation {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId ZONE = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2026-11-19T15:00:00Z");
    private static final CategorieDeConservation DOSSIER = new CategorieDeConservation(
            new IdentifiantValeur(UUID.randomUUID()), "Dossier de l'usager", true,
            Optional.of(ObjetConserve.DOSSIER_DE_L_USAGER));
    private static final CategorieDeConservation JOURNAL = new CategorieDeConservation(
            new IdentifiantValeur(UUID.randomUUID()), "Journal d'utilisation", true,
            Optional.of(ObjetConserve.JOURNAL_D_UTILISATION));

    private final List<RegleDeConservation> regles = new ArrayList<>();
    private final List<GelDeConservation> gels = new ArrayList<>();
    private final List<FaitsDeLUsager> usagers = new ArrayList<>();
    private LocalDate aujourdhui;
    private UUID usager;
    private Reperage reperage;
    private PropositionDEpuration proposition;
    private EpurationApprouvee approbation;
    private RuntimeException refus;

    @Etantdonné("un calendrier où nous sommes le {string}")
    public void calendrier(String jour) {
        aujourdhui = LocalDate.parse(jour);
    }

    @Etantdonné("un usager inscrit le {string}")
    public void usagerInscrit(String jour) {
        usager = UUID.randomUUID();
        Instant inscription = LocalDate.parse(jour).atTime(12, 0).atZone(ZONE).toInstant();
        usagers.add(new FaitsDeLUsager(usager, inscription, inscription, Optional.empty()));
    }

    @Etantdonné("la règle du dossier fixée à {int} mois après {string}")
    public void regleDuDossier(int mois, String depart) {
        regleDuDossierEnVigueur(mois, depart, "2000-01-01");
    }

    @Etantdonné("la règle du dossier fixée à {int} mois après {string} en vigueur le {string}")
    public void regleDuDossierEnVigueur(int mois, String depart, String enVigueur) {
        regles.add(consigner(DOSSIER, mois, PointDeDepart.valueOf(depart), LocalDate.parse(enVigueur)));
    }

    @Etantdonné("la règle du journal fixée à {int} mois")
    public void regleDuJournal(int mois) {
        regles.add(consigner(JOURNAL, mois, PointDeDepart.DATE_DE_L_ENTREE, LocalDate.of(2000, 1, 1)));
    }

    @Etantdonné("un gel posé sur cet usager")
    public void gelDeLUsager() {
        gels.add(GelDeConservation.surLUsager(UUID.randomUUID(), ICI, usager, acte("admin.a")));
    }

    @Etantdonné("un gel posé sur la catégorie du dossier")
    public void gelDeLaCategorie() {
        gels.add(GelDeConservation.surLaCategorie(UUID.randomUUID(), ICI, DOSSIER.id(), acte("admin.a")));
    }

    @Etantdonné("le gel est levé")
    public void gelLeve() {
        gels.set(gels.size() - 1, gels.getLast().lever(acte("admin.b")));
    }

    @Etantdonné("une proposition d'épuration faite par {string}")
    public void propositionFaitePar(String par) {
        usager = UUID.randomUUID();
        proposition = PropositionDEpuration.proposer(new Consignation(UUID.randomUUID(), ICI, par, MAINTENANT),
                List.of(ElementDEpuration.dossier(usager, LocalDate.of(2025, 1, 1), "version 1")));
    }

    @Etantdonné("{string} l'a approuvée")
    public void aApprouve(String par) {
        proposition = proposition.approuver(par, MAINTENANT, Optional.empty()).proposition();
    }

    @Quand("on repère l'échu")
    public void reperer() {
        reperage = RepereurDEcheances.reperer(new SituationDeLaConservation(new CalendrierDeConservation(regles),
                List.of(DOSSIER, JOURNAL), gels, usagers, aujourdhui, ZONE));
    }

    @Quand("on fixe la règle du journal à {int} mois")
    public void fixerLeJournal(int mois) {
        tenter(() -> consigner(JOURNAL, mois, PointDeDepart.DATE_DE_L_ENTREE, aujourdhui));
    }

    @Quand("on fixe la règle du dossier à {int} mois en vigueur le {string}")
    public void fixerLeDossier(int mois, String enVigueur) {
        tenter(() -> consigner(DOSSIER, mois, PointDeDepart.INSCRIPTION, LocalDate.parse(enVigueur)));
    }

    @Quand("{string} l'approuve")
    public void approuve(String par) {
        tenter(() -> approbation = proposition.approuver(par, MAINTENANT, Optional.empty()));
    }

    @Quand("{string} la refuse pour le motif {string}")
    public void refuse(String par, String motif) {
        tenter(() -> proposition.refuser(par, MAINTENANT, motif));
    }

    @Quand("{string} la refuse sans motif")
    public void refuseSansMotif(String par) {
        tenter(() -> proposition.refuser(par, MAINTENANT, null));
    }

    @Alors("aucun dossier n'est échu")
    public void aucunDossier() {
        assertThat(reperage.dossiers()).isEmpty();
    }

    @Alors("son dossier est échu depuis le {string}")
    public void dossierEchu(String jour) {
        assertThat(reperage.dossiers()).singleElement().satisfies(element -> {
            assertThat(element.usager()).contains(usager);
            assertThat(element.echeance()).isEqualTo(LocalDate.parse(jour));
        });
    }

    @Alors("une raison contient {string}")
    public void raison(String texte) {
        assertThat(reperage.raisons()).anyMatch(raison -> raison.contains(texte));
    }

    @Alors("le seuil du journal est le {string}")
    public void seuil(String jour) {
        assertThat(reperage.journal()).hasValueSatisfying(seuil ->
                assertThat(seuil.avant()).isEqualTo(LocalDate.parse(jour)));
    }

    @Alors("le journal n'a pas de seuil")
    public void sansSeuil() {
        assertThat(reperage.journal()).isEmpty();
    }

    @Alors("le geste est refusé avec le message {string}")
    public void refuse(String message) {
        assertThat(refus).as("un refus était attendu").isNotNull();
        assertThat(refus.getMessage()).contains(message);
    }

    @Alors("la proposition est {string}")
    public void situation(String situation) {
        assertThat(approbation.proposition().situation().name()).isEqualTo(situation);
    }

    @Alors("l'approbation vise l'usager proposé et lui seul")
    public void vise() {
        assertThat(approbation.vise(usager)).isTrue();
        assertThat(approbation.vise(UUID.randomUUID())).isFalse();
    }

    private RegleDeConservation consigner(CategorieDeConservation categorie, int mois, PointDeDepart depart,
                                          LocalDate enVigueur) {
        return new CalendrierDeConservation(regles).consigner(categorie, new TermesDeLaRegle(
                DureeDeConservation.enMois(mois), depart, enVigueur, "Calendrier approuvé, règle 12"),
                new Consignation(UUID.randomUUID(), ICI, "admin.a", MAINTENANT));
    }

    private static ActeDeGel acte(String par) {
        return new ActeDeGel("Recours en cours", "Contentieux, dossier 2026-44", par, MAINTENANT);
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }
}
