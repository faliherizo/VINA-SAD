package ca.vinaitsolution.telesoin.domain.bdd.conservation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.conservation.ActeDeGel;
import ca.vinaitsolution.telesoin.domain.conservation.ActionALEcheance;
import ca.vinaitsolution.telesoin.domain.conservation.CalendrierDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.CategorieDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DureeDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDUnePiece;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDeLUsager;
import ca.vinaitsolution.telesoin.domain.conservation.GelDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ObjetConserve;
import ca.vinaitsolution.telesoin.domain.conservation.PointDeDepart;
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
 * Étapes de « La conservation par catégorie de pièce jointe l'emporte sur celle du dossier » (US-528, CE-01 à CE-07).
 *
 * <p>Jour et instants fixes : le domaine reçoit le temps, il ne le lit pas.
 */
public class EtapesDeLaConservationParCategorieDePiece {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId ZONE = ZoneId.of("America/Toronto");
    private static final Instant INSCRIT = Instant.parse("2015-01-10T12:00:00Z");
    private static final Instant MAINTENANT = Instant.parse("2026-11-19T15:00:00Z");

    private final List<RegleDeConservation> regles = new ArrayList<>();
    private final List<GelDeConservation> gels = new ArrayList<>();
    private final List<FaitsDUnePiece> pieces = new ArrayList<>();
    private final List<CategorieDeConservation> categories = new ArrayList<>();
    private final UUID usager = UUID.randomUUID();
    private final CategorieDeConservation dossier = new CategorieDeConservation(new IdentifiantValeur(UUID.randomUUID()),
            "Dossier de l'usager", true, Optional.of(ObjetConserve.DOSSIER_DE_L_USAGER));
    private CategorieDeConservation photos;
    private LocalDate aujourdhui;
    private Reperage reperage;

    @Etantdonné("un dossier conservé 24 mois après l'inscription, inscrit en 2015, où nous sommes le {string}")
    public void dossier(String jour) {
        aujourdhui = LocalDate.parse(jour);
        categories.add(dossier);
        regle(dossier, DureeDeConservation.enMois(24), PointDeDepart.INSCRIPTION, ActionALEcheance.DETRUIRE);
    }

    @Etantdonné("le dossier s'archive à l'échéance")
    public void archiver() {
        regle(dossier, DureeDeConservation.enMois(24), PointDeDepart.INSCRIPTION, ActionALEcheance.ARCHIVER);
    }

    @Etantdonné("la catégorie des photos {string} conservée {int} mois après le dépôt")
    public void photosEnMois(String code, int mois) {
        photos(code, DureeDeConservation.enMois(mois));
    }

    @Etantdonné("la catégorie des photos {string} en conservation permanente")
    public void photosPermanentes(String code) {
        photos(code, DureeDeConservation.conservationPermanente());
    }

    @Etantdonné("la catégorie des photos {string} à fixer")
    public void photosAFixer(String code) {
        photos(code, DureeDeConservation.aFixer());
    }

    @Etantdonné("un gel posé sur la catégorie des photos")
    public void gel() {
        gels.add(GelDeConservation.surLaCategorie(UUID.randomUUID(), ICI, photos.id(),
                new ActeDeGel("Litige", "Contentieux", "admin.a", MAINTENANT)));
    }

    @Etantdonné("une photo {string} déposée le {string} à son dossier")
    public void photo(String code, String jour) {
        pieces.add(new FaitsDUnePiece(UUID.randomUUID(), usager, new IdentifiantValeur(new UUID(9, 9)), code,
                LocalDate.parse(jour).atTime(12, 0).atZone(ZONE).toInstant()));
    }

    @Quand("on repère les dossiers échus")
    public void reperer() {
        reperage = RepereurDEcheances.reperer(new SituationDeLaConservation(new CalendrierDeConservation(regles),
                categories, gels, List.of(new FaitsDeLUsager(usager, INSCRIT, INSCRIT, Optional.empty())), pieces,
                aujourdhui, ZONE));
    }

    @Alors("le dossier est proposé à la destruction")
    public void proposeALaDestruction() {
        assertThat(reperage.dossierEchu(usager)).isTrue();
    }

    @Alors("le dossier est proposé à l'archivage")
    public void proposeALArchivage() {
        assertThat(reperage.dossierEchu(usager, ActionALEcheance.ARCHIVER)).isTrue();
    }

    @Alors("le dossier n'est pas proposé")
    public void nonPropose() {
        assertThat(reperage.dossiers()).isEmpty();
    }

    @Alors("une raison dit {string}")
    public void raison(String extrait) {
        assertThat(reperage.raisons()).anyMatch(raison -> raison.contains(extrait));
    }

    @Alors("ses pièces de la catégorie sont proposées seules")
    public void piecesSeules() {
        assertThat(reperage.pieces()).singleElement().satisfies(element -> {
            assertThat(element.usager()).contains(usager);
            assertThat(element.objet()).isEqualTo(ObjetConserve.PIECES_JOINTES);
        });
    }

    private void photos(String code, DureeDeConservation duree) {
        photos = new CategorieDeConservation(new IdentifiantValeur(UUID.randomUUID()), "Photos cliniques", true,
                Optional.of(ObjetConserve.PIECES_JOINTES), Optional.of(code));
        categories.add(photos);
        regle(photos, duree, PointDeDepart.DATE_DU_DEPOT, ActionALEcheance.DETRUIRE);
    }

    private void regle(CategorieDeConservation categorie, DureeDeConservation duree, PointDeDepart depart,
                       ActionALEcheance action) {
        regles.add(new CalendrierDeConservation(regles).consigner(categorie, new TermesDeLaRegle(duree, depart,
                LocalDate.of(2020, 1, 1), "Calendrier approuvé, règle 100-12", action),
                new Consignation(UUID.randomUUID(), ICI, "admin.a", MAINTENANT)));
    }
}
