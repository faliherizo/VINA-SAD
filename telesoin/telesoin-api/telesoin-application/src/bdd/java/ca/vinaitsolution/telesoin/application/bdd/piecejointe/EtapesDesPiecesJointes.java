package ca.vinaitsolution.telesoin.application.bdd.piecejointe;

import static org.assertj.core.api.Assertions.assertThat;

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
import ca.vinaitsolution.telesoin.application.piecejointe.JoindreAuDossier;
import ca.vinaitsolution.telesoin.domain.antivirus.RegleDesFichiersNonAnalyses;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.piecejointe.CategorieDePieceJointe;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Pièces jointes au dossier » (US-418, CE-01 à CE-05), sur le cas d'utilisation et des doubles en mémoire
 * (ADR-0060, ADR-0061).
 */
public class EtapesDesPiecesJointes {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private static final Map<String, byte[]> CONTENUS = Map.of(
            "un PDF", "%PDF-1.7\nRésumé de sortie de Louise".getBytes(StandardCharsets.UTF_8),
            "une photo", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16},
            "un exécutable", "MZ\u0090 programme".getBytes(StandardCharsets.ISO_8859_1));
    private static final Map<String, ContexteAutorisation> ACTEURS = Map.of(
            "l'intervenante", new ContexteAutorisation("inf.tremblay", ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT)),
            "le pilotage", new ContexteAutorisation("pil.roy", ICI, Set.of(), Set.of(Role.ROLE_TS_PILOTAGE)));

    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final EntrepotDeDocumentsEnMemoire entrepot = new EntrepotDeDocumentsEnMemoire();
    private final ServiceDeClesEnMemoire cles = new ServiceDeClesEnMemoire();
    private final JoindreAuDossier joindre = new JoindreAuDossier(new JoindreAuDossier.Stockage(
            new PiecesJointesEnMemoire(), entrepot, new ChiffrerAuRepos(cles, new GererLesCles(cles,
            new RegistreDesClesEnMemoire(), HORLOGE, UUID::randomUUID), new SecureRandom()),
            new ControleAntivirus(new AnalyseurDeFichiersSimule(), RegleDesFichiersNonAnalyses.REFUSER)),
            new JoindreAuDossier.Dossiers(usagers, PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE),
                    referentiels.consultation()), HORLOGE, UUID::randomUUID);
    private IdentifiantUsager louise;
    private UUID piece;
    private RuntimeException refus;

    @Etantdonné("le dossier de Louise")
    public void dossierDeLouise() {
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), "Tremblay",
                "Louise", LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "essai");
        usagers.enregistrer(usager);
        louise = usager.identifiant();
    }

    @Quand("le pilotage joint {string}, {word} {word}, en {string}")
    public void pilotageJoint(String nom, String article, String nature, String categorie) {
        joindre("le pilotage", nom, article + " " + nature, categorie);
    }

    @Quand("l'intervenante joint {string}, {word} {word}, en {string}")
    public void intervenanteJoint(String nom, String article, String nature, String categorie) {
        joindre("l'intervenante", nom, article + " " + nature, categorie);
    }

    private void joindre(String acteur, String nom, String nature, String categorie) {
        try {
            piece = UUID.fromString(joindre.deposer(ACTEURS.get(acteur), louise, new JoindreAuDossier.Depot(
                    referentiels.valeur(ICI, CategorieDePieceJointe.REFERENTIEL, categorie), "Résumé de sortie", nom,
                    CONTENUS.get(nature))).identifiant());
        } catch (RuntimeException leRefus) {
            refus = leRefus;
        }
    }

    @Etantdonné("{string} joint au dossier en {string}")
    public void dejaJoint(String nom, String categorie) {
        joindre("l'intervenante", nom, "un PDF", categorie);
    }

    @Quand("l'intervenante retire la pièce pour {string}")
    public void retire(String motif) {
        joindre.retirer(ACTEURS.get("l'intervenante"), louise, piece, motif);
    }

    @Alors("la pièce est listée au dossier")
    public void listee() {
        assertThat(joindre.pieces(ACTEURS.get("le pilotage"), louise)).singleElement()
                .satisfies(vue -> assertThat(vue.identifiant()).isEqualTo(piece.toString()));
    }

    @Alors("son contenu à l'entrepôt ne laisse rien lire du PDF")
    public void chiffre() {
        assertThat(new String(entrepot.lire(ICI, louise, piece), StandardCharsets.ISO_8859_1))
                .doesNotContain("Louise").doesNotContain("%PDF");
    }

    @Alors("elle se télécharge à l'identique")
    public void telechargee() {
        assertThat(joindre.telecharger(ACTEURS.get("l'intervenante"), louise, piece).octets())
                .isEqualTo(CONTENUS.get("un PDF"));
    }

    @Alors("la pièce est listée, retirée pour {string}")
    public void retiree(String motif) {
        assertThat(joindre.pieces(ACTEURS.get("l'intervenante"), louise)).singleElement().satisfies(vue -> {
            assertThat(vue.retiree()).isTrue();
            assertThat(vue.motifRetrait()).isEqualTo(motif);
        });
    }

    @Alors("son téléchargement est refusé par la règle {string}")
    public void telechargementRefuse(String extrait) {
        try {
            joindre.telecharger(ACTEURS.get("l'intervenante"), louise, piece);
        } catch (RuntimeException leRefus) {
            refus = leRefus;
        }
        refuseParLaRegle(extrait);
    }

    @Alors("côté pièces jointes, le geste est refusé par la règle {string}")
    public void refuseParLaRegle(String extrait) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(extrait);
    }

    @Alors("côté pièces jointes, le geste est refusé faute de droit")
    public void refuseFauteDeDroit() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }
}
