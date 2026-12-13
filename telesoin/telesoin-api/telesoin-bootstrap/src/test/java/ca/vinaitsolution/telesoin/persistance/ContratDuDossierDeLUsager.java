package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.a;
import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.dans;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotDeclarationsDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.FinaliteDeConsentement;
import ca.vinaitsolution.telesoin.domain.demarrage.DepotRapportsDeDemarrage;
import ca.vinaitsolution.telesoin.domain.demarrage.IssueDeLigne;
import ca.vinaitsolution.telesoin.domain.demarrage.IssueDuSuivi;
import ca.vinaitsolution.telesoin.domain.demarrage.RapportDeDemarrage;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.piecejointe.DepotPiecesJointes;
import ca.vinaitsolution.telesoin.domain.piecejointe.FormatDeFichier;
import ca.vinaitsolution.telesoin.domain.piecejointe.PieceJointe;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.DepotConsignesDeSecurite;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports du dossier de l'usager portés en JPA au lot h-3 (US-609-h3, ADR-0229) — consignes de sécurité,
 * déclarations de consentement, pièces jointes et rapports de démarrage —, joué sur chaque SGBD : chaque écrit se relit
 * à l'identique, facultatifs compris; les refus de concurrence restent des refus métier; rien ne franchit
 * l'établissement. Les milieux de vie et les attestations hors ligne rejouent leur contrat commun aux doubles en
 * mémoire, dans les suites qui implémentent celui-ci.
 */
public interface ContratDuDossierDeLUsager extends DossierUsagerDuContratJpa {

    LocalDate JOUR = LocalDate.of(2026, 11, 2);

    DepotConsignesDeSecurite depotDesConsignes();

    DepotDeclarationsDeConsentement depotDesDeclarations();

    DepotPiecesJointes depotDesPieces();

    DepotRapportsDeDemarrage depotDesRapports();

    private DepotConsignesDeSecurite consignes() {
        return sousLaPortee(DepotConsignesDeSecurite.class, depotDesConsignes());
    }

    private DepotDeclarationsDeConsentement declarations() {
        return sousLaPortee(DepotDeclarationsDeConsentement.class, depotDesDeclarations());
    }

    private DepotPiecesJointes pieces() {
        return sousLaPortee(DepotPiecesJointes.class, depotDesPieces());
    }

    private DepotRapportsDeDemarrage rapports() {
        return sousLaPortee(DepotRapportsDeDemarrage.class, depotDesRapports());
    }

    private static ConsigneDeSecurite consigne(IdentifiantEtablissement ici, IdentifiantUsager usager,
                                               IdentifiantValeur categorie, String texte, LocalDate debut,
                                               LocalDate fin, int minutes) {
        return new ConsigneDeSecurite(UUID.randomUUID(), usager, ici, categorie, texte, debut, Optional.ofNullable(fin),
                "inf.roy", a(minutes), Optional.empty());
    }

    @Test
    @DisplayName("consignes : relues à l'identique, en vigueur au jour dit; retirées une seule fois")
    default void consignesDeSecurite() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager rose = usagerAuRegistre(ici, "Rose", "Lavoie");
        IdentifiantUsager paul = usagerAuRegistre(ici, "Paul", "Lavoie");
        IdentifiantValeur categorie = valeur(ici, "categorie-de-consigne-de-securite");
        ConsigneDeSecurite escalier = consigne(ici, rose, categorie, "Escalier", JOUR.minusDays(1), JOUR, 1);
        ConsigneDeSecurite chien = consigne(ici, rose, categorie, "Chien", JOUR.minusDays(30), null, 2);
        ConsigneDeSecurite echue = consigne(ici, paul, categorie, "Échue", JOUR.minusDays(9), JOUR.minusDays(1), 3);
        List.of(escalier, chien, echue).forEach(consignes()::ajouter);

        assertThat(consignes().deLUsager(dans(ici), rose)).containsExactly(chien, escalier);
        assertThat(consignes().parIdentifiant(dans(ici), rose, escalier.identifiant())).contains(escalier);
        assertThat(consignes().parIdentifiant(dans(ici), paul, escalier.identifiant())).isEmpty();
        assertThat(consignes().enVigueurPour(dans(ici), List.of(rose, paul), JOUR))
                .containsExactlyInAnyOrder(escalier, chien);
        assertThat(consignes().enVigueurPour(dans(ici), List.of(), JOUR)).isEmpty();

        ConsigneDeSecurite retiree = escalier.retirer("Rampe posée", "inf.roy", a(10));
        assertThatThrownBy(() -> consignes().retirer(escalier)).hasMessageContaining("Seule une consigne retirée");
        consignes().retirer(retiree);
        assertThat(consignes().parIdentifiant(dans(ici), rose, escalier.identifiant())).contains(retiree);
        assertThat(consignes().enVigueurPour(dans(ici), List.of(rose), JOUR)).containsExactly(chien);
        assertThatThrownBy(() -> consignes().retirer(escalier.retirer("Encore", "inf.roy", a(11))))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà retirée");
        ConsigneDeSecurite inconnue = consigne(ici, rose, categorie, "Inconnue", JOUR, null, 4)
                .retirer("Jamais posée", "inf.roy", a(12));
        assertThatThrownBy(() -> consignes().retirer(inconnue)).isInstanceOf(RegleMetierViolee.class);
    }

    private DeclarationDeConsentement declaration(IdentifiantEtablissement ici, IdentifiantUsager usager,
                                                  IdentifiantValeur finalite, int rang,
                                                  DeclarationDeConsentement.Nature nature, String version,
                                                  String motif) {
        return new DeclarationDeConsentement(UUID.randomUUID(), ici, usager, finalite, rang, nature,
                new DeclarationDeConsentement.Preuve(a(rang), "inf.roy",
                        valeur(ici, FinaliteDeConsentement.REFERENTIEL_DU_MOYEN), version, motif));
    }

    @Test
    @DisplayName("consentement : les déclarations se relisent par rang; deux au même rang, la seconde est refusée")
    default void declarationsDeConsentement() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager usager = usagerAuRegistre(ici, "Rita", "Roy");
        IdentifiantValeur finalite = valeur(ici, FinaliteDeConsentement.REFERENTIEL);
        DeclarationDeConsentement accord = declaration(ici, usager, finalite, 1,
                DeclarationDeConsentement.Nature.ACCORD, "Dépliant v1", null);
        DeclarationDeConsentement revocation = declaration(ici, usager, finalite, 2,
                DeclarationDeConsentement.Nature.REVOCATION, null, "Ne souhaite plus");
        declarations().ajouter(accord);
        declarations().ajouter(revocation);

        assertThat(declarations().deLUsager(ici, usager)).containsExactly(accord, revocation);
        DeclarationDeConsentement concurrente = declaration(ici, usager, finalite, 2,
                DeclarationDeConsentement.Nature.ACCORD, "Dépliant v2", null);
        assertThatThrownBy(() -> declarations().ajouter(concurrente)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("relisez l'historique");
        assertThat(declarations().deLUsager(ici, usager)).containsExactly(accord, revocation);
    }

    private static PieceJointe piece(IdentifiantEtablissement ici, IdentifiantUsager usager,
                                     IdentifiantValeur categorie, String titre, int minutes) {
        return new PieceJointe(UUID.randomUUID(), ici, usager, new PieceJointe.Description(categorie, titre),
                new PieceJointe.Fichier(titre + ".pdf", FormatDeFichier.PDF, 1234, "ab".repeat(32)),
                new PieceJointe.Depot("inf.roy", a(minutes), Analyse.nonAnalysee("antivirus non configuré")),
                Optional.empty());
    }

    @Test
    @DisplayName("pièces jointes : relues avec leur retrait, les plus récentes d'abord")
    default void piecesJointes() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager usager = usagerAuRegistre(ici, "Jean", "Côté");
        IdentifiantValeur categorie = valeur(ici, "categorie-de-piece-jointe");
        PieceJointe ordonnance = piece(ici, usager, categorie, "Ordonnance", 1);
        PieceJointe photo = piece(ici, usager, categorie, "Photo", 2);
        pieces().deposer(ordonnance);
        pieces().deposer(photo);

        PieceJointe retiree = ordonnance.retirer(new PieceJointe.Retrait("inf.roy", a(5), "Doublon"));
        pieces().retirer(retiree);

        assertThat(pieces().deLUsager(dans(ici), usager)).containsExactly(photo, retiree);
        assertThat(pieces().piece(dans(ici), ordonnance.identifiant())).contains(retiree);
        assertThat(pieces().piece(dans(ici), photo.identifiant())).contains(photo);
        assertThat(pieces().piece(dans(ici), UUID.randomUUID())).isEmpty();
        assertThat(pieces().deLUsager(dans(ici), usagerAuRegistre(ici, "Sans", "Pièce"))).isEmpty();
    }

    private static RapportDeDemarrage rapport(IdentifiantEtablissement ici, IdentifiantUsager usager, int minutes) {
        return new RapportDeDemarrage(UUID.randomUUID(), ici, "admin.roy", a(minutes), "demarrage-" + minutes + ".csv",
                "cd".repeat(32), false, List.of(
                new RapportDeDemarrage.Ligne(1, IssueDeLigne.NOUVEL_USAGER, IssueDuSuivi.OUVERTURE, usager, null,
                        List.of()),
                new RapportDeDemarrage.Ligne(2, IssueDeLigne.A_TRANCHER, IssueDuSuivi.AUCUN, null, "Homonyme",
                        List.of("nom", "naissance"))));
    }

    @Test
    @DisplayName("rapports de démarrage : relus avec leurs lignes; les récents, bornés, les plus récents d'abord")
    default void rapportsDeDemarrage() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager usager = usagerAuRegistre(ici, "Luc", "Roy");
        RapportDeDemarrage premier = rapport(ici, usager, 1);
        RapportDeDemarrage second = rapport(ici, usager, 2);
        rapports().enregistrer(premier);
        rapports().enregistrer(second);

        assertThat(rapports().parIdentifiant(dans(ici), premier.identifiant())).contains(premier);
        assertThat(rapports().parIdentifiant(dans(ici), UUID.randomUUID())).isEmpty();
        assertThat(rapports().recents(dans(ici), 1)).singleElement().satisfies(resume -> {
            assertThat(resume.identifiant()).isEqualTo(second.identifiant());
            assertThat(resume.auteur()).isEqualTo("admin.roy");
            assertThat(resume.le()).isEqualTo(a(2));
            assertThat(resume.nomFichier()).isEqualTo("demarrage-2.csv");
            assertThat(resume.empreinte()).isEqualTo("cd".repeat(32));
            assertThat(resume.comptes()).isEqualTo(second.comptes());
        });
        assertThat(rapports().recents(dans(ici), 10)).hasSize(2);
    }

    @Test
    @DisplayName("rien du dossier ne franchit l'établissement, même en nommant l'usager ou la pièce")
    default void rienNeFranchitLEtablissementDuDossier() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        IdentifiantUsager usager = usagerAuRegistre(ici, "Ève", "Roy");
        ConsigneDeSecurite consigne = consigne(ici, usager, valeur(ici, "categorie-de-consigne-de-securite"),
                "Escalier", JOUR, null, 1);
        consignes().ajouter(consigne);
        IdentifiantValeur finalite = valeur(ici, FinaliteDeConsentement.REFERENTIEL);
        declarations().ajouter(declaration(ici, usager, finalite, 1, DeclarationDeConsentement.Nature.ACCORD, "v1",
                null));
        PieceJointe piece = piece(ici, usager, valeur(ici, "categorie-de-piece-jointe"), "Ordonnance", 1);
        pieces().deposer(piece);
        RapportDeDemarrage rapport = rapport(ici, usager, 1);
        rapports().enregistrer(rapport);

        assertThat(consignes().deLUsager(dans(ailleurs), usager)).isEmpty();
        assertThat(consignes().parIdentifiant(dans(ailleurs), usager, consigne.identifiant())).isEmpty();
        assertThat(consignes().enVigueurPour(dans(ailleurs), List.of(usager), JOUR)).isEmpty();
        assertThat(declarations().deLUsager(ailleurs, usager)).isEmpty();
        assertThat(pieces().deLUsager(dans(ailleurs), usager)).isEmpty();
        assertThat(pieces().piece(dans(ailleurs), piece.identifiant())).isEmpty();
        assertThat(rapports().recents(dans(ailleurs), 10)).isEmpty();
        assertThat(rapports().parIdentifiant(dans(ailleurs), rapport.identifiant())).isEmpty();
    }
}
