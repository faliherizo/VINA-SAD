package ca.vinaitsolution.telesoin.application.usager;

import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.MAINTENANT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.CompteEtFusionEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.MessagerieDEssai;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.application.identite.DossiersEnVigueur;
import ca.vinaitsolution.telesoin.application.usager.GererLesDoublonsDUsagers.VueDoublon;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.identite.AvisAuCompte;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.MotifDeSuspension;
import ca.vinaitsolution.telesoin.domain.identite.NatureDAvisAuCompte;
import ca.vinaitsolution.telesoin.domain.identite.SuspensionDeCompte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.PartDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critère 19.7, US-647 (ADR-0244) — la fusion de deux dossiers emporte les accès de la personne : le compte du dossier
 * versé suit le dossier conservé, ou est suspendu si le conservé a déjà le sien; les consentements à ses proches
 * passent au dossier conservé; l'annulation rend tout tel qu'avant, une seule fois.
 */
@DisplayName("Compte de l'usager et fusion de dossiers (US-647)")
class CompteEtFusionDeDossiersTest {

    private static final String ORIGINE = "https://telesoin.exemple";
    private static final IdentifiantEtablissement AILLEURS = IdentifiantEtablissement.abitibiTemiscamingue();

    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes();
    private final DepotsEnMemoire.Consentements consentements = new DepotsEnMemoire.Consentements();
    private final InterfacesEnMemoire.Doublons doublons = new InterfacesEnMemoire.Doublons();
    private final CompteEtFusionEnMemoire.Suspensions suspensions = new CompteEtFusionEnMemoire.Suspensions();
    private final CompteEtFusionEnMemoire.Avis avis = new CompteEtFusionEnMemoire.Avis();
    private final CompteEtFusionEnMemoire.Reports reports = new CompteEtFusionEnMemoire.Reports();
    private final MessagerieDEssai courriels = new MessagerieDEssai(CanalDeRemise.COURRIEL);
    private final ContinuiteEnMemoire.Transaction transaction = new ContinuiteEnMemoire.Transaction();
    private final Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private final LectureDuReseauDesFusions reseau = new LectureDuReseauDesFusions(doublons);
    private final GererLesDoublonsDUsagers file = file(new AdresseDActivation(ORIGINE));
    private final DossiersEnVigueur enVigueur = new DossierEnVigueurParLesFusions(reseau);

    private ComptesALaFusion comptesALaFusion(AdresseDActivation adresse) {
        return new ComptesALaFusion(new ComptesALaFusion.Sources(comptes, suspensions, avis, usagers),
                new AvisDeFusionParCourriel(courriels, adresse, etablissement -> Optional.of("Équipe Télésoin")),
                horloge, UUID::randomUUID);
    }

    private GererLesDoublonsDUsagers file(AdresseDActivation adresse) {
        return new GererLesDoublonsDUsagers(doublons, usagers, horloge, new GererLesDoublonsDUsagers.Suites(
                new ConsequencesDeLaFusionSurLesAcces(reseau, comptesALaFusion(adresse),
                        new ConsentementsALaFusion(consentements, reports, horloge, UUID::randomUUID)), transaction::executer));
    }

    private static ContexteAutorisation inscription() {
        return new ContexteAutorisation("agent.inscription", ICI, Set.of(), Set.of(Role.ROLE_TS_INSCRIPTION));
    }

    private IdentifiantUsager fiche(String prenom, String courriel) {
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREM48553112"),
                "Tremblay", prenom, LocalDate.of(1948, 5, 31), null, courriel), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT.minusSeconds(86_400), "inscription");
        usagers.enregistrer(usager);
        return usager.identifiant();
    }

    private void compte(String connexion, IdentifiantUsager dossier) {
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(connexion, dossier.toString(),
                ICI, "Rita Tremblay", Set.of(Role.ROLE_TS_USAGER), "empreinte", false),
                MAINTENANT.minusSeconds(3_600)));
    }

    private UUID signaler(IdentifiantUsager conserve, IdentifiantUsager verse) {
        UUID identifiant = UUID.randomUUID();
        doublons.signaler(new DoublonDUsagers(identifiant, ICI, conserve, verse, DoublonDUsagers.Origine.FUSION_A40,
                Optional.empty(), MAINTENANT.minusSeconds(600), List.of()));
        return identifiant;
    }

    private Consentement consentir(IdentifiantUsager dossier, String proche) {
        Consentement consentement = Consentement.accorder(dossier, ICI, new Consentement.Beneficiaire(proche,
                TypesDeBeneficiaireDEssai.PROCHE_AIDANT, PorteeConsentement.consultationSeule()),
                MAINTENANT.minusSeconds(7_200), "agent.inscription");
        consentements.enregistrer(consentement);
        return consentement;
    }

    private boolean estActif(String connexion) {
        return comptes.parIdentifiantDeConnexion(connexion).orElseThrow().estActif();
    }

    private List<NatureDAvisAuCompte> avisDe(String connexion) {
        return avis.contenu.stream().filter(un -> un.compte().equals(connexion)).map(AvisAuCompte::nature).toList();
    }

    private List<Consentement> actifsDe(IdentifiantUsager dossier) {
        return consentements.deLUsager(inscription(), dossier).stream()
                .filter(consentement -> consentement.estActifA(MAINTENANT)).toList();
    }

    @Nested
    @DisplayName("seul le dossier versé a un compte")
    class CompteRedirige {

        private final IdentifiantUsager conserve = fiche("Rita", null);
        private final IdentifiantUsager verse = fiche("Rita M.", "rita@exemple.ca");

        @Test
        @DisplayName("le compte reste actif, sa session s'ouvre au dossier conservé, et il est avisé à l'écran")
        void redirige() {
            compte("rita-verse", verse);

            VueDoublon vue = file.fusionner(inscription(), signaler(conserve, verse), "Même personne");

            assertThat(vue.effet().surLesComptes()).isEqualTo("REDIRIGE");
            assertThat(vue.precisionAuJournal()).isEqualTo(
                    "comptes : REDIRIGE; consentements reportés : 0; avis par courriel : 0");
            assertThat(estActif("rita-verse")).isTrue();
            assertThat(enVigueur.enVigueur(ICI, verse.toString())).isEqualTo(conserve.toString());
            assertThat(avisDe("rita-verse")).containsExactly(NatureDAvisAuCompte.DOSSIER_REGROUPE);
            assertThat(suspensions.contenu).isEmpty();
            assertThat(courriels.remis).isEmpty();
            assertThat(transaction.ouvertes).isEqualTo(1);
        }

        @Test
        @DisplayName("l'annulation rend la session au dossier versé, avise une fois, et rejouée ne change rien")
        void annulation() {
            compte("rita-verse", verse);
            UUID doublon = signaler(conserve, verse);
            file.fusionner(inscription(), doublon, "Même personne");

            VueDoublon vue = file.annuler(inscription(), doublon, "Deux personnes en fait");
            new ConsequencesDeLaFusionSurLesAcces(reseau, comptesALaFusion(new AdresseDActivation(ORIGINE)),
                    new ConsentementsALaFusion(consentements, reports, horloge, UUID::randomUUID))
                    .annuler(inscription(), doublons.doublons.get(doublon));

            assertThat(vue.effet().surLesComptes()).isEqualTo("RETABLI");
            assertThat(enVigueur.enVigueur(ICI, verse.toString())).isEqualTo(verse.toString());
            assertThat(avisDe("rita-verse")).containsExactly(NatureDAvisAuCompte.DOSSIER_REGROUPE,
                    NatureDAvisAuCompte.FUSION_ANNULEE);
        }

        @Test
        @DisplayName("la file montre l'effet constaté de chaque fusion, et aucun pour un doublon à décider")
        void fileMontreLEffet() {
            compte("rita-verse", verse);
            UUID fusionne = signaler(conserve, verse);
            file.fusionner(inscription(), fusionne, "Même personne");
            signaler(fiche("Autre", null), fiche("Autre bis", null));

            assertThat(file.doublons(inscription(), false)).extracting(vue -> vue.effet().surLesComptes())
                    .containsExactly("REDIRIGE", "AUCUN");
        }
    }

    @Nested
    @DisplayName("les deux dossiers ont un compte")
    class DeuxComptes {

        private final IdentifiantUsager conserve = fiche("Rita", null);
        private final IdentifiantUsager verse = fiche("Rita M.", " rita@exemple.ca ");

        @Test
        @DisplayName("le compte du versé est suspendu pour motif typé, avisé par courriel sans donnée clinique")
        void suspendu() {
            compte("rita-conserve", conserve);
            compte("rita-verse", verse);
            UUID doublon = signaler(conserve, verse);

            VueDoublon vue = file.fusionner(inscription(), doublon, "Même personne");

            assertThat(vue.effet().surLesComptes()).isEqualTo("SUSPENDU");
            assertThat(vue.effet().courrielsRemis()).isEqualTo(1);
            assertThat(estActif("rita-verse")).isFalse();
            assertThat(estActif("rita-conserve")).isTrue();
            assertThat(suspensions.contenu).singleElement().satisfies(suspension -> {
                assertThat(suspension.compte()).isEqualTo("rita-verse");
                assertThat(suspension.motif()).isEqualTo(MotifDeSuspension.FUSION_DE_DOSSIERS);
                assertThat(suspension.cause()).isEqualTo(doublon);
            });
            assertThat(courriels.remis).singleElement().satisfies(message -> {
                assertThat(message.destinataire()).isEqualTo("rita@exemple.ca");
                assertThat(message.part()).isEqualTo(PartDeLInvitation.AVIS_DE_FUSION);
                assertThat(message.valeur()).isEqualTo(ORIGINE + "/connexion");
            });
            assertThat(avisDe("rita-conserve")).containsExactly(NatureDAvisAuCompte.AUTRE_COMPTE_SUSPENDU);
            assertThat(avisDe("rita-verse")).isEmpty();
        }

        @Test
        @DisplayName("l'annulation lève la suspension, réactive le compte, avise les deux, et rejouée ne refait rien")
        void annulation() {
            compte("rita-conserve", conserve);
            compte("rita-verse", verse);
            UUID doublon = signaler(conserve, verse);
            file.fusionner(inscription(), doublon, "Même personne");

            file.annuler(inscription(), doublon, "Deux personnes");
            ComptesALaFusion seuls = comptesALaFusion(new AdresseDActivation(ORIGINE));
            seuls.retablir(inscription(), doublon);

            assertThat(estActif("rita-verse")).isTrue();
            assertThat(suspensions.contenu).singleElement().satisfies(suspension ->
                    assertThat(suspension.estEnVigueur()).isFalse());
            assertThat(avisDe("rita-verse")).containsExactly(NatureDAvisAuCompte.FUSION_ANNULEE);
            assertThat(avisDe("rita-conserve")).containsExactly(NatureDAvisAuCompte.AUTRE_COMPTE_SUSPENDU,
                    NatureDAvisAuCompte.FUSION_ANNULEE);
            assertThat(seuls.constate(inscription(), doublon)).hasToString("RETABLI");
        }

        @Test
        @DisplayName("l'annulation lève sa suspension mais ne rouvre pas un compte qu'un décès tient encore")
        void annulationApresUnDeces() {
            compte("rita-conserve", conserve);
            compte("rita-verse", verse);
            UUID doublon = signaler(conserve, verse);
            file.fusionner(inscription(), doublon, "Même personne");
            CompteUtilisateur verseSuspendu = comptes.parIdentifiantDeConnexion("rita-verse").orElseThrow();
            suspensions.enregistrer(SuspensionDeCompte.commencer(UUID.randomUUID(), verseSuspendu,
                    MotifDeSuspension.DECES, UUID.randomUUID(), MAINTENANT));

            file.annuler(inscription(), doublon, "Deux personnes");

            assertThat(estActif("rita-verse")).isFalse();
            assertThat(suspensions.contenu).filteredOn(SuspensionDeCompte::estEnVigueur).singleElement()
                    .satisfies(suspension -> assertThat(suspension.motif()).isEqualTo(MotifDeSuspension.DECES));
        }

        @Test
        @DisplayName("un compte désactivé avant la fusion n'est ni suspendu ni réactivé par elle")
        void compteDejaInactif() {
            compte("rita-conserve", conserve);
            compte("rita-verse", verse);
            CompteUtilisateur inactif = comptes.parIdentifiantDeConnexion("rita-verse").orElseThrow();
            inactif.desactiver();
            comptes.enregistrer(inactif);
            UUID doublon = signaler(conserve, verse);

            assertThat(file.fusionner(inscription(), doublon, "Même personne").effet().surLesComptes())
                    .isEqualTo("AUCUN");
            file.annuler(inscription(), doublon, "Deux personnes");

            assertThat(estActif("rita-verse")).isFalse();
            assertThat(avis.contenu).isEmpty();
        }
    }

    @Nested
    @DisplayName("l'avis par courriel ne part pas, et la fusion n'en est pas empêchée")
    class CourrielNonRemis {

        private final IdentifiantUsager conserve = fiche("Rita", null);

        private VueDoublon fusionnerAvecCourriel(String courriel) {
            return fusionnerAvecCourriel(courriel, file);
        }

        private VueDoublon fusionnerAvecCourriel(String courriel, GererLesDoublonsDUsagers gestion) {
            IdentifiantUsager verse = fiche("Rita M.", courriel);
            compte("rita-conserve", conserve);
            compte("rita-verse", verse);
            return gestion.fusionner(inscription(), signaler(conserve, verse), "Même personne");
        }

        @Test
        @DisplayName("sans courriel à la fiche")
        void sansCourriel() {
            assertThat(fusionnerAvecCourriel(null).effet().courrielsRemis()).isZero();
            assertThat(estActif("rita-verse")).isFalse();
        }

        @Test
        @DisplayName("relais indisponible ou en panne")
        void relais() {
            courriels.disponible.set(false);
            assertThat(fusionnerAvecCourriel("rita@exemple.ca").effet().courrielsRemis()).isZero();
        }

        @Test
        @DisplayName("relais en panne à la remise")
        void panne() {
            courriels.enPanne.set(true);
            assertThat(fusionnerAvecCourriel("rita@exemple.ca").effet().courrielsRemis()).isZero();
        }

        @Test
        @DisplayName("sans adresse publique pour le lien")
        void sansAdresse() {
            assertThat(fusionnerAvecCourriel("rita@exemple.ca", file(new AdresseDActivation(" "))).effet().courrielsRemis()).isZero();
            assertThat(courriels.remis).isEmpty();
        }

        @Test
        @DisplayName("l'avis ne part que par courriel : un texto n'est pas un canal de l'avis de fusion")
        void courrielSeulement() {
            assertThatThrownBy(() -> new AvisDeFusionParCourriel(new MessagerieDEssai(CanalDeRemise.TEXTO),
                    new AdresseDActivation(ORIGINE), etablissement -> Optional.empty()))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("les consentements aux proches (ADR-0028)")
    class Consentements {

        private final IdentifiantUsager conserve = fiche("Rita", null);
        private final IdentifiantUsager verse = fiche("Rita M.", null);

        @Test
        @DisplayName("reportés au dossier conservé, où l'usager peut les révoquer; celui que le conservé a déjà prime")
        void reportes() {
            consentir(verse, "proche.paul");
            consentir(verse, "proche.lea");
            Consentement deja = consentir(conserve, "proche.lea");

            VueDoublon vue = file.fusionner(inscription(), signaler(conserve, verse), "Même personne");

            assertThat(vue.effet().consentementsReportes()).isEqualTo(2);
            assertThat(actifsDe(verse)).isEmpty();
            assertThat(actifsDe(conserve)).extracting(Consentement::beneficiaire)
                    .containsExactlyInAnyOrder("proche.paul", "proche.lea");
            assertThat(actifsDe(conserve)).filteredOn(c -> c.beneficiaire().equals("proche.lea"))
                    .extracting(Consentement::identifiant).containsExactly(deja.identifiant());
            assertThat(consentements.deLUsager(inscription(), verse)).allSatisfy(revoque ->
                    assertThat(revoque.motifRevocation()).contains(ConsentementsALaFusion.MOTIF_DU_REPORT));
        }

        @Test
        @DisplayName("l'annulation les rend au versé, sauf celui que l'usager a révoqué entre-temps, une seule fois")
        void rendus() {
            consentir(verse, "proche.paul");
            consentir(verse, "proche.lea");
            Consentement dejaAuConserve = consentir(conserve, "proche.marc");
            UUID doublon = signaler(conserve, verse);
            file.fusionner(inscription(), doublon, "Même personne");
            Consentement revoque = actifsDe(conserve).stream()
                    .filter(c -> c.beneficiaire().equals("proche.lea")).findFirst().orElseThrow();
            revoque.revoquer("Retiré par l'usager", MAINTENANT);
            consentements.enregistrer(revoque);

            file.annuler(inscription(), doublon, "Deux personnes");
            new ConsentementsALaFusion(consentements, reports, horloge, UUID::randomUUID)
                    .retablir(inscription(), doublon);

            assertThat(actifsDe(verse)).extracting(Consentement::beneficiaire).containsExactly("proche.paul");
            assertThat(actifsDe(conserve)).extracting(Consentement::identifiant)
                    .containsExactly(dejaAuConserve.identifiant());
            assertThat(reports.contenu).allSatisfy(report -> assertThat(report.estRetabli()).isTrue());
        }
    }

    @Nested
    @DisplayName("une chaîne de fusions")
    class Chaine {

        @Test
        @DisplayName("le compte d'un dossier déjà versé suit le dernier conservé et compte comme son côté")
        void chaine() {
            IdentifiantUsager premier = fiche("Rita", null);
            IdentifiantUsager deuxieme = fiche("Rita M.", null);
            IdentifiantUsager troisieme = fiche("R. Tremblay", "rita@exemple.ca");
            compte("rita-premier", premier);
            compte("rita-troisieme", troisieme);
            file.fusionner(inscription(), signaler(deuxieme, premier), "Même personne");

            VueDoublon vue = file.fusionner(inscription(), signaler(troisieme, deuxieme), "Même personne");

            assertThat(vue.effet().surLesComptes()).isEqualTo("SUSPENDU");
            assertThat(estActif("rita-premier")).isFalse();
            assertThat(estActif("rita-troisieme")).isTrue();
            assertThat(enVigueur.enVigueur(ICI, premier.toString())).isEqualTo(troisieme.toString());
        }
    }

    @Nested
    @DisplayName("le dossier en vigueur d'une session")
    class DossierEnVigueur {

        @Test
        @DisplayName("une identité qui n'est pas un dossier se garde telle quelle")
        void pasUnDossier() {
            assertThat(enVigueur.enVigueur(ICI, "agent.inscription")).isEqualTo("agent.inscription");
            assertThat(enVigueur.enVigueur(ICI, null)).isNull();
            assertThat(DossiersEnVigueur.AUCUNE_FUSION.enVigueur(ICI, "x")).isEqualTo("x");
        }

        @Test
        @DisplayName("la fusion d'un autre établissement ne redirige pas : le réseau se lit sous le sien")
        void autreEtablissement() {
            IdentifiantUsager conserve = fiche("Rita", null);
            IdentifiantUsager verse = fiche("Rita M.", null);
            file.fusionner(inscription(), signaler(conserve, verse), "Même personne");

            assertThat(enVigueur.enVigueur(AILLEURS, verse.toString())).isEqualTo(verse.toString());
        }
    }
}
