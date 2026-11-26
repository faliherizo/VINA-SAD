package ca.vinaitsolution.telesoin.application.piecejointe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.antivirus.ControleAntivirus;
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
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.antivirus.RegleDesFichiersNonAnalyses;
import ca.vinaitsolution.telesoin.domain.chronologie.PieceDuDossier;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.piecejointe.CategorieDePieceJointe;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Les pièces jointes dans l'export du dossier (critères 3.7 et 3.8, ADR-0130) : la même garde que leur consultation,
 * les pièces versées au dossier décrites, le contenu d'une pièce lu à la demande et revérifié, une pièce retirée
 * jamais livrée.
 */
@DisplayName("Pièces jointes au dossier exporté (ADR-0130)")
class PiecesJointesAuDossierTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private static final ContexteAutorisation INFIRMIERE = new ContexteAutorisation("inf.tremblay", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));
    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pil.roy", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PILOTAGE));

    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final PiecesJointesEnMemoire depot = new PiecesJointesEnMemoire();
    private final EntrepotDeDocumentsEnMemoire entrepot = new EntrepotDeDocumentsEnMemoire();
    private final ServiceDeClesEnMemoire cles = new ServiceDeClesEnMemoire();
    private final ChiffrerAuRepos chiffrement = new ChiffrerAuRepos(cles, new GererLesCles(cles,
            new RegistreDesClesEnMemoire(), HORLOGE, UUID::randomUUID), new SecureRandom());
    private final PorteeDuDossier portee = PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE);
    private final JoindreAuDossier joindre = new JoindreAuDossier(new JoindreAuDossier.Stockage(depot, entrepot,
            chiffrement, new ControleAntivirus(new AnalyseurDeFichiersSimule(),
            RegleDesFichiersNonAnalyses.ACCEPTER_EN_LE_SIGNALANT)),
            new JoindreAuDossier.Dossiers(usagers, portee, referentiels.consultation()), HORLOGE, UUID::randomUUID);
    private final PiecesJointesAuDossier source = new PiecesJointesAuDossier(depot,
            new PiecesJointesAuDossier.Contenus(entrepot, chiffrement), portee, referentiels.consultation());
    private final IdentifiantUsager louise = inscrire();

    private IdentifiantUsager inscrire() {
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), "Tremblay",
                "Louise", LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "essai");
        usagers.enregistrer(usager);
        return usager.identifiant();
    }

    private UUID deposer(String categorie, String nom, byte[] contenu) {
        return UUID.fromString(joindre.deposer(INFIRMIERE, louise, new JoindreAuDossier.Depot(
                referentiels.valeur(ICI, CategorieDePieceJointe.REFERENTIEL, categorie), "Titre " + nom, nom,
                contenu)).identifiant());
    }

    @Test
    @DisplayName("décrit chaque pièce versée — catégorie, fichier, empreinte, dépôt, antivirus — et livre son contenu")
    void decritEtLivre() {
        UUID resume = deposer("DOCUMENT_CLINIQUE", "resume.pdf", JoindreAuDossierTest.PDF);
        UUID photo = deposer("PHOTO_CLINIQUE", "plaie.jpg", JoindreAuDossierTest.JPEG);
        joindre.retirer(INFIRMIERE, louise, photo, "Mauvais usager");

        List<PieceDuDossier> pieces = source.pieces(PILOTE, louise);

        assertThat(source.module()).isEqualTo(new CleDeModule("dossier-sante"));
        assertThat(pieces).extracting(PieceDuDossier::identifiant).containsExactlyInAnyOrder(resume, photo);
        PieceDuDossier pdf = pieces.stream().filter(piece -> piece.identifiant().equals(resume)).findFirst()
                .orElseThrow();
        assertThat(pdf.description().categorie()).isEqualTo("Document clinique");
        assertThat(pdf.description().titre()).isEqualTo("Titre resume.pdf");
        assertThat(pdf.fichier().nom()).isEqualTo("resume.pdf");
        assertThat(pdf.fichier().typeDuContenu()).isEqualTo("application/pdf");
        assertThat(pdf.fichier().taille()).isEqualTo(JoindreAuDossierTest.PDF.length);
        assertThat(pdf.fichier().empreinte()).isEqualTo(JoindreAuDossier.empreinte(JoindreAuDossierTest.PDF));
        assertThat(pdf.depot().par()).isEqualTo("inf.tremblay");
        assertThat(pdf.depot().le()).isEqualTo(MAINTENANT);
        assertThat(pdf.depot().analyse()).isEqualTo("SAIN");
        assertThat(pdf.estRetiree()).isFalse();
        assertThat(source.contenu(PILOTE, louise, pdf)).isEqualTo(JoindreAuDossierTest.PDF);

        PieceDuDossier retiree = pieces.stream().filter(PieceDuDossier::estRetiree).findFirst().orElseThrow();
        assertThat(retiree.retrait().orElseThrow().motif()).isEqualTo("Mauvais usager");
        assertThatThrownBy(() -> source.contenu(PILOTE, louise, retiree)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("retirée");
    }

    @Test
    @DisplayName("un contenu qui ne correspond plus à son empreinte interrompt l'export")
    void empreinte() {
        UUID resume = deposer("DOCUMENT_CLINIQUE", "resume.pdf", JoindreAuDossierTest.PDF);
        PieceDuDossier pdf = source.pieces(PILOTE, louise).getFirst();
        entrepot.deposer(ICI, louise, resume, chiffrement.chiffrer(ICI, "%PDF-1.7 substitué".getBytes(
                java.nio.charset.StandardCharsets.UTF_8)));

        assertThatThrownBy(() -> source.contenu(PILOTE, louise, pdf)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("empreinte");
    }

    @Test
    @DisplayName("refus par défaut : sans la permission de consulter les pièces, rien n'est lisible ni lu")
    void refusParDefaut() {
        deposer("DOCUMENT_CLINIQUE", "resume.pdf", JoindreAuDossierTest.PDF);
        PieceDuDossier pdf = source.pieces(PILOTE, louise).getFirst();
        ContexteAutorisation parc = new ContexteAutorisation("parc", ICI, Set.of(), Set.of(Role.ROLE_TS_PARC));

        assertThat(source.estLisible(PILOTE, louise)).isTrue();
        assertThat(source.estLisible(parc, louise)).isFalse();
        assertThatThrownBy(() -> source.pieces(parc, louise)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> source.contenu(parc, louise, pdf)).isInstanceOf(AccesRefuse.class);
    }
}
