package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partenaire.PiecesPourLesPartenaires;
import ca.vinaitsolution.telesoin.domain.piecejointe.CategorieDePieceJointe;
import ca.vinaitsolution.telesoin.domain.piecejointe.DepotPiecesJointes;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import ca.vinaitsolution.telesoin.domain.piecejointe.FormatDeFichier;
import ca.vinaitsolution.telesoin.domain.piecejointe.PieceJointe;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 8.2 (ADR-0080) : le partenaire ne reçoit qu'une pièce non retirée, de l'usager, intacte. */
@DisplayName("Pièces du dossier offertes aux partenaires (critère 8.2)")
class PiecesDuDossierPourLesPartenairesTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantValeur ORDONNANCES = new IdentifiantValeur(UUID.randomUUID());
    private static final byte[] CONTENU = "%PDF-ordonnance".getBytes(StandardCharsets.UTF_8);
    private static final ContexteAutorisation CONTEXTE = new ContexteAutorisation("partenaire.julie", ICI, Set.of(),
            Set.of());

    private final DepotPiecesJointes depot = mock(DepotPiecesJointes.class);
    private final EntrepotDeDocuments entrepot = mock(EntrepotDeDocuments.class);
    private final ChiffrementDesDonnees chiffrement = mock(ChiffrementDesDonnees.class);
    private final ConsulterLesReferentiels referentiels = mock(ConsulterLesReferentiels.class);
    private final PiecesDuDossierPourLesPartenaires adaptateur = new PiecesDuDossierPourLesPartenaires(
            new PiecesDuDossierPourLesPartenaires.Stockage(depot, entrepot, chiffrement), referentiels);

    private static PieceJointe piece(IdentifiantUsager usager, String empreinte) {
        return new PieceJointe(UUID.randomUUID(), ICI, usager, new PieceJointe.Description(ORDONNANCES,
                "Ordonnance de pansements"), new PieceJointe.Fichier("ordonnance.pdf", FormatDeFichier.PDF,
                CONTENU.length, empreinte), new PieceJointe.Depot("inf.a", Instant.parse("2027-03-01T14:00:00Z"),
                        ca.vinaitsolution.telesoin.domain.antivirus.Analyse.nonAnalysee(null)),
                Optional.empty());
    }

    @BeforeEach
    void preparer() {
        when(referentiels.resolveur(ICI, CategorieDePieceJointe.REFERENTIEL)).thenReturn(id -> new ValeurDeReferentiel(
                id, ICI, CategorieDePieceJointe.REFERENTIEL, "ORDONNANCE", new Libelles("Ordonnance", "Prescription"),
                1, true, null, new TreeMap<>(), null));
    }

    @Test
    @DisplayName("décrit les pièces non retirées et remet un contenu intact")
    void decrireEtRemettre() {
        PieceJointe ordonnance = piece(LOUISE, PiecesDuDossierPourLesPartenaires.empreinte("SHA-256", CONTENU));
        PieceJointe retiree = piece(LOUISE, "0".repeat(64)).retirer(new PieceJointe.Retrait("inf.a",
                Instant.parse("2027-03-02T14:00:00Z"), "Doublon"));
        when(depot.deLUsager(CONTEXTE, LOUISE)).thenReturn(List.of(ordonnance, retiree));
        when(depot.piece(CONTEXTE, ordonnance.identifiant())).thenReturn(Optional.of(ordonnance));
        when(depot.piece(CONTEXTE, retiree.identifiant())).thenReturn(Optional.of(retiree));
        when(entrepot.lire(ICI, LOUISE, ordonnance.identifiant())).thenReturn(new byte[] {9});
        when(chiffrement.dechiffrer(eq(ICI), any())).thenReturn(CONTENU);

        assertThat(adaptateur.deLUsager(CONTEXTE, LOUISE)).containsExactly(new PiecesPourLesPartenaires.PieceDecrite(
                ordonnance.identifiant(), "Ordonnance de pansements", ordonnance.description().categorie(), "Ordonnance",
                "ordonnance.pdf", false));
        assertThat(adaptateur.piece(CONTEXTE, LOUISE, retiree.identifiant())).get()
                .extracting(PiecesPourLesPartenaires.PieceDecrite::retiree).isEqualTo(true);
        PiecesPourLesPartenaires.Contenu contenu = adaptateur.contenu(CONTEXTE, LOUISE, ordonnance.identifiant());
        assertThat(contenu.octets()).isEqualTo(CONTENU);
        assertThat(contenu.typeDuContenu()).isEqualTo("application/pdf");
        assertThat(contenu.nomDuFichier()).isEqualTo("ordonnance.pdf");
        assertThatThrownBy(() -> adaptateur.contenu(CONTEXTE, LOUISE, retiree.identifiant()))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("refuse la pièce d'un autre usager et un contenu altéré")
    void refuser() {
        PieceJointe ailleurs = piece(new IdentifiantUsager(UUID.randomUUID()),
                PiecesDuDossierPourLesPartenaires.empreinte("SHA-256", CONTENU));
        PieceJointe alteree = piece(LOUISE, "0".repeat(64));
        when(depot.piece(CONTEXTE, ailleurs.identifiant())).thenReturn(Optional.of(ailleurs));
        when(depot.piece(CONTEXTE, alteree.identifiant())).thenReturn(Optional.of(alteree));
        when(chiffrement.dechiffrer(eq(ICI), any())).thenReturn(CONTENU);

        assertThat(adaptateur.piece(CONTEXTE, LOUISE, ailleurs.identifiant())).isEmpty();
        assertThatThrownBy(() -> adaptateur.contenu(CONTEXTE, LOUISE, ailleurs.identifiant()))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> adaptateur.contenu(CONTEXTE, LOUISE, alteree.identifiant()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("empreinte");
    }

    @Test
    @DisplayName("un algorithme d'empreinte absent est une erreur de configuration, jamais un contenu accepté")
    void algorithmeAbsent() {
        assertThatThrownBy(() -> PiecesDuDossierPourLesPartenaires.empreinte("SHA-INCONNU", CONTENU))
                .isInstanceOf(IllegalStateException.class);
    }
}
