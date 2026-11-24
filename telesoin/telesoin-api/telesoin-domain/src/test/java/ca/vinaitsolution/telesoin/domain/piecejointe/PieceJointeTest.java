package ca.vinaitsolution.telesoin.domain.piecejointe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Pièces jointes au dossier (critère 3.7, ADR-0061) : formats, catégories, dépôt et retrait. */
@DisplayName("Pièces jointes au dossier (critère 3.7)")
class PieceJointeTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(UUID.randomUUID());
    private static final Instant LE = Instant.parse("2027-03-01T15:00:00Z");
    private static final String EMPREINTE = "a".repeat(64);
    private static final Analyse SAINE = new Analyse(EtatDAnalyse.SAIN, "ClamAV : aucune menace");
    private static final IdentifiantValeur DOCUMENTS = new IdentifiantValeur(UUID.randomUUID());

    private static CategorieDePieceJointe categorie(boolean active, Set<FormatDeFichier.Famille> familles, long taille) {
        return new CategorieDePieceJointe(DOCUMENTS, "Document clinique", active, familles, taille);
    }

    private static PieceJointe.Fichier fichier(FormatDeFichier format, long taille) {
        return new PieceJointe.Fichier("resume.pdf", format, taille, EMPREINTE);
    }

    private static PieceJointe deposee() {
        return PieceJointe.deposer(UUID.randomUUID(), ICI, LOUISE, categorie(true,
                EnumSet.of(FormatDeFichier.Famille.DOCUMENTS), 100), "Résumé", fichier(FormatDeFichier.PDF, 10),
                new PieceJointe.Depot("inf.tremblay", LE, SAINE));
    }

    @Nested
    @DisplayName("Formats reconnus au contenu")
    class Formats {

        @Test
        @DisplayName("chaque format se reconnaît à sa signature; le reste n'est pas reconnu")
        void reconnaitre() {
            assertThat(FormatDeFichier.reconnaitre("%PDF-1.7".getBytes())).contains(FormatDeFichier.PDF);
            assertThat(FormatDeFichier.reconnaitre(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0}))
                    .contains(FormatDeFichier.JPEG);
            assertThat(FormatDeFichier.reconnaitre(new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A}))
                    .contains(FormatDeFichier.PNG);
            assertThat(FormatDeFichier.reconnaitre("ID3\u0004".getBytes())).contains(FormatDeFichier.MP3);
            assertThat(FormatDeFichier.reconnaitre(new byte[] {0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'i', 's', 'o', 'm'}))
                    .contains(FormatDeFichier.MP4);
            assertThat(FormatDeFichier.reconnaitre("MZ exécutable".getBytes())).isEmpty();
            assertThat(FormatDeFichier.reconnaitre(new byte[] {'%'})).isEmpty();
            assertThat(FormatDeFichier.reconnaitre(null)).isEmpty();
            assertThat(FormatDeFichier.MP4.typeDuContenu()).isEqualTo("video/mp4");
            assertThat(FormatDeFichier.PNG.famille()).isEqualTo(FormatDeFichier.Famille.PHOTOS);
        }
    }

    @Nested
    @DisplayName("Catégories")
    class Categories {

        private ValeurDeReferentiel valeur(Map<String, String> attributs) {
            return new ValeurDeReferentiel(DOCUMENTS, ICI, CategorieDePieceJointe.REFERENTIEL, "DOCUMENT_CLINIQUE",
                    Libelles.francais("Document clinique"), 0, true, null, new TreeMap<>(attributs), null);
        }

        @Test
        @DisplayName("les attributs disent les familles acceptées et la taille, bornée au plafond de la plateforme")
        void depuis() {
            CategorieDePieceJointe photos = CategorieDePieceJointe.depuis(valeur(Map.of(
                    CategorieDePieceJointe.ATTRIBUT_FORMATS, "PHOTOS", CategorieDePieceJointe.ATTRIBUT_TAILLE, "3")));
            assertThat(photos.accepte(FormatDeFichier.JPEG)).isTrue();
            assertThat(photos.accepte(FormatDeFichier.PDF)).isFalse();
            assertThat(photos.tailleMaximale()).isEqualTo(3L * 1024 * 1024);

            CategorieDePieceJointe tous = CategorieDePieceJointe.depuis(valeur(Map.of(
                    CategorieDePieceJointe.ATTRIBUT_FORMATS, "TOUS", CategorieDePieceJointe.ATTRIBUT_TAILLE, "500")));
            assertThat(tous.accepte(FormatDeFichier.MP4)).isTrue();
            assertThat(tous.tailleMaximale()).isEqualTo(CategorieDePieceJointe.TAILLE_PLAFOND_MO * 1024 * 1024);

            CategorieDePieceJointe defaut = CategorieDePieceJointe.depuis(valeur(Map.of()));
            assertThat(defaut.familles()).containsExactlyInAnyOrder(FormatDeFichier.Famille.values());
            assertThat(defaut.tailleMaximale()).isEqualTo(CategorieDePieceJointe.TAILLE_PAR_DEFAUT_MO * 1024 * 1024);
            assertThat(categorie(true, null, 1).familles()).hasSize(3);
            assertThat(categorie(true, Set.of(), 1).familles()).hasSize(3);
        }

        @Test
        @DisplayName("la déclaration du référentiel porte ses deux attributs et des semences pour chaque famille")
        void declaration() {
            assertThat(CategorieDePieceJointe.declaration().cle()).isEqualTo(CategorieDePieceJointe.REFERENTIEL);
            assertThat(CategorieDePieceJointe.choixDeFormats()).containsExactly("TOUS", "DOCUMENTS", "PHOTOS",
                    "MEDIAS");
        }
    }

    @Test
    @DisplayName("sans contenu hors de la base, l'effacement des contenus n'efface rien")
    void aucunContenu() {
        assertThat(ca.vinaitsolution.telesoin.domain.donnees.EffacementDesContenus.AUCUN.effacerLUsager(ICI, LOUISE)).isZero();
        assertThat(ca.vinaitsolution.telesoin.domain.donnees.EffacementDesContenus.AUCUN.effacerLEtablissement(ICI)).isZero();
        assertThat(ca.vinaitsolution.telesoin.domain.donnees.EffacementDesContenus.AUCUN.effacerDesPieces(ICI, LOUISE,
                java.util.Set.of(java.util.UUID.randomUUID()))).isZero();
    }

    @Nested
    @DisplayName("Dépôt et retrait")
    class DepotEtRetrait {

        @Test
        @DisplayName("une catégorie inactive, un format refusé ou un fichier trop gros ne se déposent pas")
        void refus() {
            PieceJointe.Depot depot = new PieceJointe.Depot("inf.tremblay", LE, SAINE);
            Set<FormatDeFichier.Famille> documents = EnumSet.of(FormatDeFichier.Famille.DOCUMENTS);
            PieceJointe.Depot infecte = new PieceJointe.Depot("inf.tremblay", LE,
                    new Analyse(EtatDAnalyse.MENACE, "Eicar-Test-Signature"));
            assertThatThrownBy(() -> PieceJointe.deposer(UUID.randomUUID(), ICI, LOUISE, categorie(true, documents,
                    100), "Titre", fichier(FormatDeFichier.PDF, 10), infecte)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("menace");
            assertThat(PieceJointe.deposer(UUID.randomUUID(), ICI, LOUISE, categorie(true, documents, 100), "Titre",
                    fichier(FormatDeFichier.PDF, 10), new PieceJointe.Depot("inf.tremblay", LE,
                            Analyse.nonAnalysee("Service indisponible"))).depot().analyse().estNonAnalysee()).isTrue();
            assertThatThrownBy(() -> PieceJointe.deposer(UUID.randomUUID(), ICI, LOUISE, categorie(false, documents,
                    100), "Titre", fichier(FormatDeFichier.PDF, 10), depot)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("n'est plus une catégorie active");
            assertThatThrownBy(() -> PieceJointe.deposer(UUID.randomUUID(), ICI, LOUISE, categorie(true, documents,
                    100), "Titre", fichier(FormatDeFichier.JPEG, 10), depot)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("image/jpeg");
            assertThatThrownBy(() -> PieceJointe.deposer(UUID.randomUUID(), ICI, LOUISE, categorie(true, documents,
                    100), "Titre", fichier(FormatDeFichier.PDF, 101), depot)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("dépasse la taille");
        }

        @Test
        @DisplayName("une pièce se retire une fois, avec un motif, et reste la même pièce")
        void retrait() {
            PieceJointe piece = deposee();
            assertThat(piece.estRetiree()).isFalse();
            PieceJointe retiree = piece.retirer(new PieceJointe.Retrait("inf.gagnon", LE, " Mauvais usager "));
            assertThat(retiree.estRetiree()).isTrue();
            assertThat(retiree.retrait().orElseThrow().motif()).isEqualTo("Mauvais usager");
            assertThat(retiree.identifiant()).isEqualTo(piece.identifiant());
            assertThatThrownBy(() -> retiree.retirer(new PieceJointe.Retrait("x", LE, "y")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà été retirée");
        }

        @Test
        @DisplayName("le nom du fichier perd ses chemins et caractères de contrôle; chaque partie est exigée")
        void invariants() {
            assertThat(new PieceJointe.Fichier("../../etc/passwd\u0000.pdf", FormatDeFichier.PDF, 1, EMPREINTE).nom())
                    .isEqualTo(".._.._etc_passwd_.pdf");
            assertThatThrownBy(() -> new PieceJointe.Fichier("a.pdf", FormatDeFichier.PDF, 0, EMPREINTE))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("vide");
            assertThatThrownBy(() -> new PieceJointe.Fichier("a.pdf", FormatDeFichier.PDF, 1, "abc"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("SHA-256");
            assertThatThrownBy(() -> new PieceJointe.Fichier("a.pdf", FormatDeFichier.PDF, 1, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PieceJointe.Fichier(" ", FormatDeFichier.PDF, 1, EMPREINTE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PieceJointe.Fichier("x".repeat(256), FormatDeFichier.PDF, 1, EMPREINTE))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("dépasse");
            assertThatThrownBy(() -> new PieceJointe.Description(DOCUMENTS, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PieceJointe.Depot(null, LE, SAINE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PieceJointe.Depot(" ", LE, SAINE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PieceJointe.Depot("x", null, SAINE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PieceJointe.Depot("x", LE, null)).isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new PieceJointe.Retrait(null, LE, "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PieceJointe.Retrait(" ", LE, "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PieceJointe.Retrait("x", null, "m")).isInstanceOf(RegleMetierViolee.class);
            PieceJointe piece = deposee();
            assertThatThrownBy(() -> new PieceJointe(null, ICI, LOUISE, piece.description(), piece.fichier(),
                    piece.depot(), null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PieceJointe(UUID.randomUUID(), null, LOUISE, piece.description(),
                    piece.fichier(), piece.depot(), null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PieceJointe(UUID.randomUUID(), ICI, null, piece.description(),
                    piece.fichier(), piece.depot(), null)).isInstanceOf(RegleMetierViolee.class);
            assertThat(new PieceJointe(UUID.randomUUID(), ICI, LOUISE, piece.description(), piece.fichier(),
                    piece.depot(), null).retrait()).isEqualTo(Optional.empty());
        }
    }
}
