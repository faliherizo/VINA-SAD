package ca.vinaitsolution.telesoin.application.piecejointe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.antivirus.ControleAntivirus;
import ca.vinaitsolution.telesoin.application.antivirus.FichierRefuseParLAntivirus;
import ca.vinaitsolution.telesoin.application.cles.ChiffrerAuRepos;
import ca.vinaitsolution.telesoin.application.cles.GererLesCles;
import ca.vinaitsolution.telesoin.application.doubles.AnalyseurDeFichiersSimule;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.EntrepotDeDocumentsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PiecesJointesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.RegistreDesClesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ServiceDeClesEnMemoire;
import ca.vinaitsolution.telesoin.domain.antivirus.RegleDesFichiersNonAnalyses;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.piecejointe.CategorieDePieceJointe;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Pièces jointes au dossier (critère 3.7, ADR-0061) : formats reconnus et acceptés par catégorie, contenu chiffré par
 * la clé de l'établissement et revérifié au téléchargement, retrait motivé, refus par défaut; contrôle antivirus à la
 * réception (ADR-0094).
 */
@DisplayName("Pièces jointes au dossier (critère 3.7)")
class JoindreAuDossierTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private static final ContexteAutorisation INFIRMIERE = new ContexteAutorisation("inf.tremblay", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));
    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pil.roy", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PILOTAGE));
    static final byte[] PDF = "%PDF-1.7\nRésumé d'hospitalisation".getBytes(StandardCharsets.UTF_8);
    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F'};

    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final PiecesJointesEnMemoire depot = new PiecesJointesEnMemoire();
    private final EntrepotDeDocumentsEnMemoire entrepot = new EntrepotDeDocumentsEnMemoire();
    private final ServiceDeClesEnMemoire cles = new ServiceDeClesEnMemoire();
    private final ChiffrerAuRepos chiffrement = new ChiffrerAuRepos(cles, new GererLesCles(cles,
            new RegistreDesClesEnMemoire(), HORLOGE, UUID::randomUUID), new SecureRandom());
    private final AnalyseurDeFichiersSimule analyseur = new AnalyseurDeFichiersSimule();
    private final JoindreAuDossier joindre = joindre(RegleDesFichiersNonAnalyses.ACCEPTER_EN_LE_SIGNALANT);
    private final JoindreAuDossier joindreSousRefus = joindre(RegleDesFichiersNonAnalyses.REFUSER);
    private final IdentifiantUsager louise = inscrire();

    private JoindreAuDossier joindre(RegleDesFichiersNonAnalyses regle) {
        return new JoindreAuDossier(new JoindreAuDossier.Stockage(depot, entrepot, chiffrement,
                new ControleAntivirus(analyseur, regle)), new JoindreAuDossier.Dossiers(usagers,
                PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), referentiels.consultation()),
                HORLOGE, UUID::randomUUID);
    }

    private IdentifiantUsager inscrire() {
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), "Tremblay",
                "Louise", LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "essai");
        usagers.enregistrer(usager);
        return usager.identifiant();
    }

    private UUID categorie(String code) {
        return referentiels.valeur(ICI, CategorieDePieceJointe.REFERENTIEL, code);
    }

    private JoindreAuDossier.VuePiece deposer(String categorie, String nom, byte[] contenu) {
        return joindre.deposer(INFIRMIERE, louise, new JoindreAuDossier.Depot(categorie(categorie),
                "Résumé de sortie", nom, contenu));
    }

    @Test
    @DisplayName("un PDF déposé se liste, son contenu est chiffré à l'entrepôt et se relit à l'identique")
    void depotEtTelechargement() {
        JoindreAuDossier.VuePiece vue = deposer("DOCUMENT_CLINIQUE", "resume.pdf", PDF);

        assertThat(vue.typeDuContenu()).isEqualTo("application/pdf");
        assertThat(vue.libelleCategorie()).isEqualTo("Document clinique");
        assertThat(vue.taille()).isEqualTo(PDF.length);
        assertThat(vue.deposeePar()).isEqualTo("inf.tremblay");
        assertThat(vue.analyse()).isEqualTo("SAIN");
        assertThat(vue.detailDeLAnalyse()).isEqualTo("Aucune menace détectée (simulé).");
        assertThat(joindre.pieces(PILOTE, louise)).extracting(JoindreAuDossier.VuePiece::titre)
                .containsExactly("Résumé de sortie");
        UUID piece = UUID.fromString(vue.identifiant());
        byte[] stocke = entrepot.lire(ICI, louise, piece);
        assertThat(new String(stocke, StandardCharsets.ISO_8859_1)).doesNotContain("hospitalisation");

        JoindreAuDossier.Contenu contenu = joindre.telecharger(PILOTE, louise, piece);
        assertThat(contenu.octets()).isEqualTo(PDF);
        assertThat(contenu.nomDuFichier()).isEqualTo("resume.pdf");
    }

    @Test
    @DisplayName("le format se reconnaît au contenu : non reconnu, ou refusé par la catégorie, rien n'est déposé")
    void formats() {
        assertThatThrownBy(() -> deposer("DOCUMENT_CLINIQUE", "virus.pdf", "MZ\u0090 exécutable".getBytes(
                StandardCharsets.ISO_8859_1))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("non reconnu");
        assertThatThrownBy(() -> deposer("DOCUMENT_CLINIQUE", "plaie.jpg", JPEG)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("n'accepte pas ce format");
        assertThatThrownBy(() -> deposer("DOCUMENT_CLINIQUE", "vide.pdf", null)).isInstanceOf(RegleMetierViolee.class);
        assertThat(deposer("PHOTO_CLINIQUE", "plaie.jpg", JPEG).typeDuContenu()).isEqualTo("image/jpeg");
        assertThat(entrepot.nombre()).isOne();
    }

    @Test
    @DisplayName("ADR-0094 : un fichier infecté est refusé sous les deux règles; rien n'atteint l'entrepôt ni le dossier")
    void infecte() {
        for (JoindreAuDossier cas : new JoindreAuDossier[] {joindre, joindreSousRefus}) {
            assertThatThrownBy(() -> cas.deposer(INFIRMIERE, louise, new JoindreAuDossier.Depot(
                    categorie("DOCUMENT_CLINIQUE"), "Résumé", "resume.pdf", AnalyseurDeFichiersSimule.pdfInfecte())))
                    .isInstanceOf(FichierRefuseParLAntivirus.class).hasMessageContaining("menace");
        }
        assertThat(entrepot.nombre()).isZero();
        assertThat(joindre.pieces(PILOTE, louise)).isEmpty();
    }

    @Test
    @DisplayName("ADR-0094 : service indisponible — la pièce entre en le signalant, ou est refusée, selon la règle")
    void nonAnalysee() {
        analyseur.rendreIndisponible();

        assertThatThrownBy(() -> joindreSousRefus.deposer(INFIRMIERE, louise, new JoindreAuDossier.Depot(
                categorie("DOCUMENT_CLINIQUE"), "Résumé", "resume.pdf", PDF)))
                .isInstanceOf(FichierRefuseParLAntivirus.class).hasMessageContaining("n'a pas pu analyser");
        assertThat(entrepot.nombre()).isZero();

        JoindreAuDossier.VuePiece vue = deposer("DOCUMENT_CLINIQUE", "resume.pdf", PDF);
        assertThat(vue.analyse()).isEqualTo("NON_ANALYSE");
        assertThat(vue.detailDeLAnalyse()).isEqualTo(AnalyseurDeFichiersSimule.INDISPONIBLE);
        assertThat(joindre.pieces(PILOTE, louise)).extracting(JoindreAuDossier.VuePiece::analyse)
                .containsExactly("NON_ANALYSE");
    }

    @Test
    @DisplayName("un contenu altéré à l'entrepôt ne se télécharge pas; une pièce d'un autre dossier est introuvable")
    void integrite() {
        UUID piece = UUID.fromString(deposer("DOCUMENT_CLINIQUE", "resume.pdf", PDF).identifiant());
        byte[] altere = entrepot.lire(ICI, louise, piece);
        altere[altere.length - 1] ^= 1;
        entrepot.deposer(ICI, louise, piece, altere);

        assertThatThrownBy(() -> joindre.telecharger(INFIRMIERE, louise, piece)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("altéré");
        IdentifiantUsager autre = inscrire();
        assertThatThrownBy(() -> joindre.telecharger(INFIRMIERE, autre, piece))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> joindre.pieces(INFIRMIERE, new IdentifiantUsager(UUID.randomUUID())))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("un contenu qui ne correspond plus à son empreinte ne se télécharge pas")
    void empreinteRevérifiee() {
        ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees trompeur =
                new ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees() {
                    @Override
                    public byte[] chiffrer(IdentifiantEtablissement etablissement, byte[] clair) {
                        return clair.clone();
                    }

                    @Override
                    public byte[] dechiffrer(IdentifiantEtablissement etablissement, byte[] chiffre) {
                        return "%PDF-1.7 substitué".getBytes(StandardCharsets.UTF_8);
                    }
                };
        JoindreAuDossier substitue = new JoindreAuDossier(new JoindreAuDossier.Stockage(depot, entrepot, trompeur,
                new ControleAntivirus(analyseur, RegleDesFichiersNonAnalyses.REFUSER)),
                new JoindreAuDossier.Dossiers(usagers, PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(),
                        HORLOGE), referentiels.consultation()), HORLOGE, UUID::randomUUID);
        UUID piece = UUID.fromString(substitue.deposer(INFIRMIERE, louise, new JoindreAuDossier.Depot(
                categorie("DOCUMENT_CLINIQUE"), "Résumé", "resume.pdf", PDF)).identifiant());

        assertThatThrownBy(() -> substitue.telecharger(INFIRMIERE, louise, piece))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("empreinte");
    }

    @Test
    @DisplayName("le retrait est motivé, une fois; la pièce reste listée, retirée, et ne se télécharge plus")
    void retrait() {
        UUID piece = UUID.fromString(deposer("DOCUMENT_CLINIQUE", "resume.pdf", PDF).identifiant());

        JoindreAuDossier.VuePiece retiree = joindre.retirer(INFIRMIERE, louise, piece, "Mauvais usager");

        assertThat(retiree.retiree()).isTrue();
        assertThat(retiree.motifRetrait()).isEqualTo("Mauvais usager");
        assertThat(retiree.retireePar()).isEqualTo("inf.tremblay");
        assertThat(joindre.pieces(INFIRMIERE, louise)).singleElement()
                .satisfies(vue -> assertThat(vue.retiree()).isTrue());
        assertThatThrownBy(() -> joindre.telecharger(INFIRMIERE, louise, piece))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("retirée");
        assertThatThrownBy(() -> joindre.retirer(INFIRMIERE, louise, piece, "Encore"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà été retirée");
    }

    @Test
    @DisplayName("refus par défaut : le pilotage lit mais ne dépose ni ne retire; sans permission, rien")
    void refusParDefaut() {
        UUID piece = UUID.fromString(deposer("DOCUMENT_CLINIQUE", "resume.pdf", PDF).identifiant());
        assertThatThrownBy(() -> joindre.deposer(PILOTE, louise, new JoindreAuDossier.Depot(
                categorie("DOCUMENT_CLINIQUE"), "x", "x.pdf", PDF))).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> joindre.retirer(PILOTE, louise, piece, "x")).isInstanceOf(AccesRefuse.class);
        ContexteAutorisation parc = new ContexteAutorisation("parc", ICI, Set.of(), Set.of(Role.ROLE_TS_PARC));
        assertThatThrownBy(() -> joindre.pieces(parc, louise)).isInstanceOf(AccesRefuse.class);
        assertThat(Arrays.equals(PDF, JPEG)).isFalse();
    }
}
