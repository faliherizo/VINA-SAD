package ca.vinaitsolution.telesoin.application.bdd.piecejointe;

import static org.assertj.core.api.Assertions.assertThat;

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
import ca.vinaitsolution.telesoin.application.piecejointe.JoindreAuDossier;
import ca.vinaitsolution.telesoin.domain.antivirus.RegleDesFichiersNonAnalyses;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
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
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Analyse antivirus des fichiers reçus » (US-445, CE-01 à CE-05, ADR-0094), sur le cas d'utilisation, des
 * doubles en mémoire et l'analyseur simulé, fidèle au contrat du port.
 */
public class EtapesDeLAnalyseAntivirus {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private static final ContexteAutorisation INTERVENANTE = new ContexteAutorisation("inf.tremblay", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));
    private static final byte[] PDF_SAIN = "%PDF-1.7\nCompte rendu de Robert".getBytes(StandardCharsets.UTF_8);

    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final EntrepotDeDocumentsEnMemoire entrepot = new EntrepotDeDocumentsEnMemoire();
    private final ServiceDeClesEnMemoire cles = new ServiceDeClesEnMemoire();
    private final AnalyseurDeFichiersSimule analyseur = new AnalyseurDeFichiersSimule();
    private JoindreAuDossier joindre;
    private IdentifiantUsager robert;
    private RuntimeException refus;

    @Etantdonné("le dossier de Robert")
    public void dossierDeRobert() {
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("GAGR52110518"), "Gagnon",
                "Robert", LocalDate.of(1952, 11, 5), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "essai");
        usagers.enregistrer(usager);
        robert = usager.identifiant();
    }

    @Etantdonné("l'antivirus disponible et la règle {string}")
    public void disponible(String regle) {
        configurer(regle);
    }

    @Etantdonné("l'antivirus indisponible et la règle {string}")
    public void indisponible(String regle) {
        analyseur.rendreIndisponible();
        configurer(regle);
    }

    private void configurer(String regle) {
        joindre = new JoindreAuDossier(new JoindreAuDossier.Stockage(new PiecesJointesEnMemoire(), entrepot,
                new ChiffrerAuRepos(cles, new GererLesCles(cles, new RegistreDesClesEnMemoire(), HORLOGE,
                        UUID::randomUUID), new SecureRandom()),
                new ControleAntivirus(analyseur, RegleDesFichiersNonAnalyses.valueOf(regle))),
                new JoindreAuDossier.Dossiers(usagers, PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(),
                        HORLOGE), referentiels.consultation()), HORLOGE, UUID::randomUUID);
    }

    @Quand("l'intervenante joint au dossier de Robert un PDF sain")
    public void joindreSain() {
        joindre(PDF_SAIN);
    }

    @Quand("l'intervenante joint au dossier de Robert un PDF infecté")
    public void joindreInfecte() {
        joindre(AnalyseurDeFichiersSimule.pdfInfecte());
    }

    private void joindre(byte[] contenu) {
        try {
            joindre.deposer(INTERVENANTE, robert, new JoindreAuDossier.Depot(referentiels.valeur(ICI,
                    CategorieDePieceJointe.REFERENTIEL, "DOCUMENT_CLINIQUE"), "Compte rendu", "compte-rendu.pdf",
                    contenu));
        } catch (RuntimeException leRefus) {
            refus = leRefus;
        }
    }

    @Alors("la pièce de Robert est listée avec le verdict {string}")
    public void verdict(String verdict) {
        assertThat(refus).isNull();
        assertThat(joindre.pieces(INTERVENANTE, robert)).singleElement()
                .satisfies(vue -> assertThat(vue.analyse()).isEqualTo(verdict));
    }

    @Alors("la raison du verdict est {string}")
    public void raison(String raison) {
        assertThat(joindre.pieces(INTERVENANTE, robert)).singleElement()
                .satisfies(vue -> assertThat(vue.detailDeLAnalyse()).isEqualTo(raison));
    }

    @Alors("le fichier est refusé par l'antivirus : {string}")
    public void refuse(String extrait) {
        assertThat(refus).isInstanceOf(FichierRefuseParLAntivirus.class).hasMessageContaining(extrait);
    }

    @Alors("rien n'atteint l'entrepôt ni le dossier de Robert")
    public void rien() {
        assertThat(entrepot.nombre()).isZero();
        assertThat(joindre.pieces(INTERVENANTE, robert)).isEmpty();
    }
}
