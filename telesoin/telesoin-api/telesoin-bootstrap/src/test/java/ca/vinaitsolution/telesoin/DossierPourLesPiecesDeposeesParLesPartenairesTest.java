package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partenaire.DossierPourLesPiecesDeposees;
import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;
import ca.vinaitsolution.telesoin.domain.piecejointe.CategorieDePieceJointe;
import ca.vinaitsolution.telesoin.domain.piecejointe.DepotPiecesJointes;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import ca.vinaitsolution.telesoin.domain.piecejointe.FormatDeFichier;
import ca.vinaitsolution.telesoin.domain.piecejointe.PieceJointe;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** Critère 8.4 (ADR-0089) : quarantaine chiffrée hors du dossier, puis versement par les règles des pièces jointes. */
@DisplayName("Dossier pour les pièces déposées par les partenaires (critère 8.4)")
class DossierPourLesPiecesDeposeesParLesPartenairesTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(UUID.randomUUID());
    private static final Instant MIDI = Instant.parse("2027-03-10T17:00:00Z");
    private static final byte[] PDF = "%PDF-1.7 rapport".getBytes(StandardCharsets.UTF_8);
    private static final byte[] CHIFFRE = {9, 9};
    private static final ContexteAutorisation CONTEXTE = new ContexteAutorisation("inf.a", ICI, Set.of(), Set.of());

    private final DepotPiecesJointes depot = mock(DepotPiecesJointes.class);
    private final EntrepotDeDocuments entrepot = mock(EntrepotDeDocuments.class);
    private final ChiffrementDesDonnees chiffrement = mock(ChiffrementDesDonnees.class);
    private final ConsulterLesReferentiels referentiels = mock(ConsulterLesReferentiels.class);
    private final DossierPourLesPiecesDeposeesParLesPartenaires dossier =
            new DossierPourLesPiecesDeposeesParLesPartenaires(
                    new PiecesDuDossierPourLesPartenaires.Stockage(depot, entrepot, chiffrement), referentiels);

    private static PieceDeposeeParLePartenaire depose() {
        return new PieceDeposeeParLePartenaire(UUID.randomUUID(), ICI, UUID.randomUUID(), UUID.randomUUID(), LOUISE,
                PieceDeposeeParLePartenaire.Fichier.recu("Rapport de visite", "rapport.pdf", "application/pdf", PDF),
                new Analyse(EtatDAnalyse.NON_ANALYSE, null),
                new PieceDeposeeParLePartenaire.Trace("julie", MIDI), Optional.empty());
    }

    private static ValeurDeReferentiel categorie(String formats, boolean active) {
        TreeMap<String, String> attributs = new TreeMap<>();
        attributs.put(CategorieDePieceJointe.ATTRIBUT_FORMATS, formats);
        return new ValeurDeReferentiel(new IdentifiantValeur(UUID.randomUUID()), ICI, CategorieDePieceJointe.REFERENTIEL,
                formats, new Libelles("Catégorie " + formats, "Category"), 1, active, null, attributs, null);
    }

    @Test
    @DisplayName("la quarantaine chiffre le contenu à l'entrepôt de l'usager, sous l'identifiant du dépôt, et le relit")
    void quarantaine() {
        PieceDeposeeParLePartenaire recu = depose();
        when(chiffrement.chiffrer(ICI, PDF)).thenReturn(CHIFFRE);
        when(entrepot.lire(ICI, LOUISE, recu.identifiant())).thenReturn(CHIFFRE);
        when(chiffrement.dechiffrer(ICI, CHIFFRE)).thenReturn(PDF);

        dossier.mettreEnQuarantaine(CONTEXTE, recu, PDF);
        verify(entrepot).deposer(ICI, LOUISE, recu.identifiant(), CHIFFRE);
        assertThat(dossier.contenuEnQuarantaine(CONTEXTE, recu)).isEqualTo(PDF);
        verify(depot, never()).deposer(any());
    }

    @Test
    @DisplayName("les catégories offertes sont les valeurs actives du référentiel des pièces jointes")
    void categories() {
        ValeurDeReferentiel documents = categorie("DOCUMENTS", true);
        when(referentiels.referentiel(ICI, CategorieDePieceJointe.REFERENTIEL)).thenReturn(Referentiel.de(
                CategorieDePieceJointe.declaration(), ICI, List.of(documents, categorie("MEDIAS", false))));
        assertThat(dossier.categories(CONTEXTE)).containsExactly(new DossierPourLesPiecesDeposees.Categorie(
                documents.id().valeur().toString(), "Catégorie DOCUMENTS"));
    }

    @Test
    @DisplayName("le versement crée une pièce jointe sous un nouvel identifiant, contenu chiffré; la catégorie décide")
    void verser() {
        ValeurDeReferentiel documents = categorie("DOCUMENTS", true);
        ValeurDeReferentiel photos = categorie("PHOTOS", true);
        when(referentiels.exigerActive(ICI, CategorieDePieceJointe.REFERENTIEL, documents.id().valeur()))
                .thenReturn(documents);
        when(referentiels.exigerActive(ICI, CategorieDePieceJointe.REFERENTIEL, photos.id().valeur()))
                .thenReturn(photos);
        when(chiffrement.chiffrer(eq(ICI), any())).thenReturn(CHIFFRE);
        UUID piece = UUID.randomUUID();
        PieceDeposeeParLePartenaire accepte = depose().accepter(piece, documents.id().valeur(), "inf.a", MIDI);

        dossier.verser(CONTEXTE, accepte, PDF);
        verify(entrepot).deposer(ICI, LOUISE, piece, CHIFFRE);
        ArgumentCaptor<PieceJointe> versee = ArgumentCaptor.forClass(PieceJointe.class);
        verify(depot).deposer(versee.capture());
        assertThat(versee.getValue().identifiant()).isEqualTo(piece);
        assertThat(versee.getValue().usager()).isEqualTo(LOUISE);
        assertThat(versee.getValue().description().titre()).isEqualTo("Rapport de visite");
        assertThat(versee.getValue().description().categorie()).isEqualTo(documents.id());
        assertThat(versee.getValue().fichier()).isEqualTo(new PieceJointe.Fichier("rapport.pdf", FormatDeFichier.PDF,
                PDF.length, accepte.fichier().empreinte()));
        assertThat(versee.getValue().depot()).isEqualTo(new PieceJointe.Depot("julie", MIDI,
                new Analyse(EtatDAnalyse.NON_ANALYSE, null)));

        PieceDeposeeParLePartenaire versPhotos = depose().accepter(UUID.randomUUID(), photos.id().valeur(), "inf.a",
                MIDI);
        assertThatThrownBy(() -> dossier.verser(CONTEXTE, versPhotos, PDF)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("n'accepte pas ce format");
    }
}
