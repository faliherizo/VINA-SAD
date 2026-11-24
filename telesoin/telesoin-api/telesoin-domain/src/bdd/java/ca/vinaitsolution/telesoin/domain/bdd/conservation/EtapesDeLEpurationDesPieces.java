package ca.vinaitsolution.telesoin.domain.bdd.conservation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.conservation.ActeDeGel;
import ca.vinaitsolution.telesoin.domain.conservation.CalendrierDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.CategorieDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DureeDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ElementDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.EpurationApprouvee;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDUnePiece;
import ca.vinaitsolution.telesoin.domain.conservation.GelDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ObjetConserve;
import ca.vinaitsolution.telesoin.domain.conservation.PointDeDepart;
import ca.vinaitsolution.telesoin.domain.conservation.PropositionDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.RapportDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.RegleDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.Reperage;
import ca.vinaitsolution.telesoin.domain.conservation.RepereurDEcheances;
import ca.vinaitsolution.telesoin.domain.conservation.SituationDeLaConservation;
import ca.vinaitsolution.telesoin.domain.conservation.TermesDeLaRegle;
import ca.vinaitsolution.telesoin.domain.donnees.CibleDeLaDestruction;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « L'épuration des pièces jointes d'une catégorie documentaire » (US-442, CE-01 à CE-09).
 *
 * <p>Jour et instants fixes : le domaine reçoit le temps, il ne le lit pas.
 */
public class EtapesDeLEpurationDesPieces {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId ZONE = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2026-11-19T15:00:00Z");

    private final List<RegleDeConservation> regles = new ArrayList<>();
    private final List<GelDeConservation> gels = new ArrayList<>();
    private final List<FaitsDUnePiece> pieces = new ArrayList<>();
    private final List<CategorieDeConservation> categories = new ArrayList<>();
    private final Map<String, IdentifiantValeur> categoriesDocumentaires = new HashMap<>();
    private final UUID usager = UUID.randomUUID();
    private LocalDate aujourdhui;
    private CategorieDeConservation photos;
    private Reperage reperage;
    private PropositionDEpuration proposition;
    private EpurationApprouvee approbation;
    private RapportDEpuration.Resultat resultat;
    private RuntimeException refus;

    @Etantdonné("une conservation des pièces où nous sommes le {string}")
    public void jour(String jour) {
        aujourdhui = LocalDate.parse(jour);
    }

    @Etantdonné("une catégorie de conservation des pièces qui vise la catégorie documentaire {string}")
    public void categorieDesPieces(String code) {
        photos = new CategorieDeConservation(new IdentifiantValeur(UUID.randomUUID()), "Photos cliniques", true,
                Optional.of(ObjetConserve.PIECES_JOINTES), Optional.of(code));
        categories.add(photos);
    }

    @Etantdonné("une catégorie de conservation des pièces qui ne désigne aucune catégorie documentaire")
    public void categorieSansCible() {
        categories.add(new CategorieDeConservation(new IdentifiantValeur(UUID.randomUUID()), "Pièces diverses", true,
                Optional.of(ObjetConserve.PIECES_JOINTES), Optional.empty()));
    }

    @Etantdonné("la règle des pièces fixée à {int} mois après le dépôt")
    public void regle(int mois) {
        regles.add(new CalendrierDeConservation(regles).consigner(photos, new TermesDeLaRegle(
                DureeDeConservation.enMois(mois), PointDeDepart.DATE_DU_DEPOT, LocalDate.of(2000, 1, 1),
                "Calendrier approuvé, règle 300-04"), new Consignation(UUID.randomUUID(), ICI, "admin.a", MAINTENANT)));
    }

    @Etantdonné("une pièce {string} déposée le {string}")
    public void piece(String code, String jour) {
        IdentifiantValeur categorie = categoriesDocumentaires.computeIfAbsent(code,
                inconnu -> new IdentifiantValeur(UUID.randomUUID()));
        pieces.add(new FaitsDUnePiece(UUID.randomUUID(), usager, categorie, code,
                LocalDate.parse(jour).atTime(12, 0).atZone(ZONE).toInstant()));
    }

    @Etantdonné("un gel posé sur l'usager des pièces")
    public void gelDeLUsager() {
        gels.add(GelDeConservation.surLUsager(UUID.randomUUID(), ICI, usager, acte()));
    }

    @Etantdonné("un gel posé sur la catégorie des pièces")
    public void gelDeLaCategorie() {
        gels.add(GelDeConservation.surLaCategorie(UUID.randomUUID(), ICI, photos.id(), acte()));
    }

    @Etantdonné("une proposition d'effacer les pièces de l'usager, faite par {string}")
    public void proposition(String par) {
        proposition = PropositionDEpuration.proposer(new Consignation(UUID.randomUUID(), ICI, par, MAINTENANT),
                List.of(ElementDEpuration.pieces(usager, new IdentifiantValeur(UUID.randomUUID()),
                        LocalDate.of(2024, 11, 19), 2, "version 1")));
    }

    @Quand("on repère les pièces échues")
    public void reperer() {
        reperage = RepereurDEcheances.reperer(new SituationDeLaConservation(new CalendrierDeConservation(regles),
                categories, gels, List.of(), pieces, aujourdhui, ZONE));
    }

    @Quand("{string} approuve l'effacement des pièces")
    public void approuver(String par) {
        approbation = proposition.approuver(par, MAINTENANT, Optional.empty());
    }

    @Quand("on cible une destruction de pièces jointes qui n'en nomme aucune")
    public void cibleVide() {
        try {
            CibleDeLaDestruction.piecesJointes(usager, Set.of());
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }

    @Quand("le rapport consigne l'effacement de {int} pièces")
    public void rapport(int nombre) {
        List<UUID> effacees = new ArrayList<>();
        for (int rang = 0; rang < nombre; rang++) {
            effacees.add(UUID.randomUUID());
        }
        resultat = RapportDEpuration.Resultat.piecesEffacees(1, "%d pièce(s) effacée(s)".formatted(nombre),
                UUID.randomUUID(), nombre * 2L, effacees);
    }

    @Alors("aucune pièce n'est proposée")
    public void aucune() {
        assertThat(reperage.pieces()).isEmpty();
    }

    @Alors("une raison des pièces dit {string}")
    public void raison(String extrait) {
        assertThat(reperage.raisons()).anyMatch(raison -> raison.contains(extrait));
    }

    @Alors("{int} pièce est proposée pour l'usager, sous le seuil du {string}")
    public void proposee(int nombre, String seuil) {
        assertThat(reperage.pieces()).hasSize(1);
        ElementDEpuration element = reperage.pieces().getFirst();
        assertThat(element.usager()).contains(usager);
        assertThat(element.volume()).isEqualTo(nombre);
        assertThat(element.echeance()).isEqualTo(LocalDate.parse(seuil));
    }

    @Alors("l'approbation ouvre l'effacement des pièces de l'usager, mais pas la destruction de son dossier")
    public void cloisonnee() {
        assertThat(approbation.viseDesPieces(usager)).isTrue();
        assertThat(approbation.vise(usager)).isFalse();
    }

    @Alors("la destruction de pièces est refusée parce que {string}")
    public void refusee(String extrait) {
        assertThat(refus).isNotNull().hasMessageContaining(extrait);
    }

    @Alors("le résultat est {string} et nomme {int} pièces")
    public void resultat(String issue, int nombre) {
        assertThat(resultat.issue().libelle()).isEqualTo(issue);
        assertThat(resultat.effaces()).hasSize(nombre);
    }

    private static ActeDeGel acte() {
        return new ActeDeGel("Plainte", "Commissaire aux plaintes", "admin.a", MAINTENANT);
    }
}
