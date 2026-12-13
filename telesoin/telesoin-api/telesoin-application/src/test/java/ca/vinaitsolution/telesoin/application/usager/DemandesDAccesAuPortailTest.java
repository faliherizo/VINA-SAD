package ca.vinaitsolution.telesoin.application.usager;

import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.AILLEURS;
import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.personnel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DemandesDAccesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.consentement.FinaliteDeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.usager.CoordonneeDeRemiseAbsente;
import ca.vinaitsolution.telesoin.domain.usager.DelaiDesDemandesDAcces;
import ca.vinaitsolution.telesoin.domain.usager.DemandeDAccesAuPortail;
import ca.vinaitsolution.telesoin.domain.usager.DemandeDAccesDejaTraitee;
import ca.vinaitsolution.telesoin.domain.usager.DemandeDAccesIntrouvable;
import ca.vinaitsolution.telesoin.domain.usager.DemandeDAccesInvalide;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLaDemandeDAcces;
import ca.vinaitsolution.telesoin.domain.usager.FinalitePortailAbsente;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.InvitationDejaActive;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessageDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.OrigineDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.PartDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.PortailNonConsenti;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemiseIndisponible;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Demande d'accès au portail par l'usager (US-650, ADR-0244)")
class DemandesDAccesAuPortailTest {

    private static final String COURRIEL = "rita@exemple.invalid";
    private static final ContexteAutorisation INFIRMIERE = personnel(Role.ROLE_TS_INTERVENANT);

    private final DemandesDAccesDEssai banc = new DemandesDAccesDEssai();
    private final PortailDeLUsagerDEssai portail = banc.portail;

    private UUID deposerRita(String courriel) {
        return banc.deposer(ICI, DemandesDAccesDEssai.saisie("Rita", "Tremblay", courriel, LangueDeLInvitation.FRANCAIS));
    }

    private List<DeclarationDeConsentement> declarations(IdentifiantUsager usager) {
        return portail.declarations.deLUsager(ICI, usager);
    }

    private void aucunEffet(IdentifiantUsager usager, UUID demande) {
        assertThat(portail.courriels.remis).isEmpty();
        assertThat(portail.invitations.contenu).isEmpty();
        assertThat(declarations(usager)).isEmpty();
        assertThat(banc.lue(demande).suivi().etat()).isEqualTo(EtatDeLaDemandeDAcces.EN_ATTENTE);
    }

    @Nested
    @DisplayName("dépôt")
    class Depot {

        @Test
        @DisplayName("la demande entre dans la file, et rien d'autre : aucun envoi, aucun accord, aucune invitation")
        void fileSeulement() {
            IdentifiantUsager rita = banc.inscrire(ICI, "Rita", "Tremblay", COURRIEL);
            banc.delai.set(new DelaiDesDemandesDAcces(7));

            UUID demande = deposerRita(COURRIEL);

            DemandeDAccesAuPortail recue = banc.lue(demande);
            assertThat(recue.etablissement()).isEqualTo(ICI);
            assertThat(recue.reception().echeance()).isEqualTo(PortailDeLUsagerDEssai.DEBUT.plus(Duration.ofDays(7)));
            assertThat(recue.estAExaminer(PortailDeLUsagerDEssai.DEBUT)).isTrue();
            aucunEffet(rita, demande);
        }
    }

    @Nested
    @DisplayName("concordance automatique, hors de la requête")
    class Concordance {

        @Test
        @DisplayName("une seule fiche et le même courriel : accord consigné, lien seul au courriel de la fiche")
        void accepteeSeule() {
            IdentifiantUsager rita = banc.inscrire(ICI, "Rita", "Tremblay", COURRIEL);
            UUID demande = banc.deposer(ICI, DemandesDAccesDEssai.saisie("RITA", "tremblay", " Rita@Exemple.invalid ",
                    LangueDeLInvitation.ANGLAIS));

            assertThat(banc.traiter.traiter(ICI)).isEqualTo(new TraiterLesDemandesDAcces.Bilan(0, 1, 1));

            DeclarationDeConsentement accord = declarations(rita).getFirst();
            assertThat(accord.nature()).isEqualTo(Nature.ACCORD);
            assertThat(accord.preuve().recueilliPar()).isEqualTo("systeme");
            assertThat(accord.preuve().moyen().valeur()).isEqualTo(portail.referentiels.valeur(ICI,
                    FinaliteDeConsentement.REFERENTIEL_DU_MOYEN, AccordDeLaDemandeParFinalite.MOYEN));
            assertThat(accord.preuve().versionDuTexte()).isEqualTo(AccordDeLaDemandeParFinalite.TEXTE_DE_LA_DEMANDE);
            InvitationAuPortailDeLUsager invitation = portail.invitations.contenu.getFirst();
            assertThat(invitation.origine()).isEqualTo(OrigineDeLInvitation.DEMANDE_DE_L_USAGER);
            assertThat(invitation.usager()).isEqualTo(rita);
            MessageDInvitation message = portail.courriels.remis.getFirst();
            assertThat(portail.courriels.remis).hasSize(1);
            assertThat(portail.textos.remis).isEmpty();
            assertThat(message.destinataire()).isEqualTo(COURRIEL);
            assertThat(message.part()).isEqualTo(PartDeLInvitation.LIEN_SANS_CODE);
            assertThat(message.langue()).isEqualTo(LangueDeLInvitation.ANGLAIS);
            assertThat(message.valeur()).startsWith(PortailDeLUsagerDEssai.ORIGINE + "/activation#jeton=")
                    .endsWith("&demande=1");
            DemandeDAccesAuPortail acceptee = banc.lue(demande);
            assertThat(acceptee.suivi().etat()).isEqualTo(EtatDeLaDemandeDAcces.ACCEPTEE);
            assertThat(acceptee.suivi().traitement().usager()).isEqualTo(rita);
            assertThat(acceptee.suivi().examineeA()).isEqualTo(PortailDeLUsagerDEssai.DEBUT);
        }

        @Test
        @DisplayName("l'invitation de la demande s'active sans code, date de naissance exigée, second facteur imposé")
        void activationSansCode() {
            banc.inscrire(ICI, "Rita", "Tremblay", COURRIEL);
            deposerRita(COURRIEL);
            banc.traiter.traiter(ICI);
            String lien = portail.courriels.remis.getFirst().valeur();
            String jeton = lien.substring(lien.indexOf("jeton=") + 6, lien.indexOf('&'));

            ActiverLeCompteDuPortail.CompteActive compte = portail.activer.activer(new ActiverLeCompteDuPortail.Demande(
                    jeton, "", DemandesDAccesDEssai.NAISSANCE, "Un mot de passe assez long 650"));

            assertThat(compte.secondFacteurImpose()).isTrue();
        }

        @Test
        @DisplayName("courriel différent, homonymes, aucune fiche ou fiche d'un autre établissement : la demande attend")
        void attend() {
            IdentifiantUsager rita = banc.inscrire(ICI, "Rita", "Tremblay", COURRIEL);
            UUID autreCourriel = deposerRita("quelquun@exemple.invalid");
            banc.inscrire(ICI, "Paul", "Gagnon", "paul@exemple.invalid");
            banc.inscrire(ICI, "Paul", "Gagnon", "paul@exemple.invalid");
            UUID homonymes = banc.deposer(ICI, DemandesDAccesDEssai.saisie("Paul", "Gagnon", "paul@exemple.invalid",
                    LangueDeLInvitation.FRANCAIS));
            UUID personne = banc.deposer(ICI, DemandesDAccesDEssai.saisie("Zoé", "Inconnue", "zoe@exemple.invalid",
                    LangueDeLInvitation.FRANCAIS));
            banc.inscrire(AILLEURS, "Léa", "Roy", "lea@exemple.invalid");
            UUID ailleurs = banc.deposer(ICI, DemandesDAccesDEssai.saisie("Léa", "Roy", "lea@exemple.invalid",
                    LangueDeLInvitation.FRANCAIS));

            assertThat(banc.traiter.traiter(ICI)).isEqualTo(new TraiterLesDemandesDAcces.Bilan(0, 4, 0));

            for (UUID demande : List.of(autreCourriel, homonymes, personne, ailleurs)) {
                aucunEffet(rita, demande);
                assertThat(banc.lue(demande).estAExaminer(portail.maintenant.get())).isFalse();
            }
            assertThat(banc.traiter.traiter(ICI)).as("examinée une seule fois")
                    .isEqualTo(new TraiterLesDemandesDAcces.Bilan(0, 0, 0));
        }

        @Test
        @DisplayName("concordance, mais compte déjà ouvert ou courriel indisponible : rien n'est consigné, elle attend")
        void invitationImpossible() {
            IdentifiantUsager rita = banc.inscrire(ICI, "Rita", "Tremblay", COURRIEL);
            portail.ouvrirLeCompteDeLUsager(rita);
            UUID compteOuvert = deposerRita(COURRIEL);
            banc.traiter.traiter(ICI);
            aucunEffet(rita, compteOuvert);

            DemandesDAccesDEssai autre = new DemandesDAccesDEssai();
            IdentifiantUsager autreRita = autre.inscrire(ICI, "Rita", "Tremblay", COURRIEL);
            autre.portail.courriels.disponible.set(false);
            UUID indisponible = autre.deposer(ICI, DemandesDAccesDEssai.saisie("Rita", "Tremblay", COURRIEL,
                    LangueDeLInvitation.FRANCAIS));

            assertThat(autre.traiter.traiter(ICI).acceptees()).isZero();
            assertThat(autre.portail.declarations.deLUsager(ICI, autreRita)).isEmpty();
            assertThat(autre.lue(indisponible).suivi().etat()).isEqualTo(EtatDeLaDemandeDAcces.EN_ATTENTE);
        }

        @Test
        @DisplayName("au bout du délai, la demande est épurée, quel que soit son état")
        void epuration() {
            banc.inscrire(ICI, "Rita", "Tremblay", COURRIEL);
            deposerRita(COURRIEL);
            deposerRita("autre@exemple.invalid");
            banc.traiter.traiter(ICI);
            portail.avancer(Duration.ofDays(30));

            assertThat(banc.traiter.traiter(ICI)).isEqualTo(new TraiterLesDemandesDAcces.Bilan(2, 0, 0));
            assertThat(banc.demandes.contenu).isEmpty();
        }
    }

    @Nested
    @DisplayName("file du personnel")
    class File {

        @Test
        @DisplayName("les demandes en attente de l'établissement seul, les plus anciennes d'abord, paginées")
        void consulter() {
            UUID premiere = deposerRita("rita@exemple.invalid");
            portail.avancer(Duration.ofMinutes(1));
            UUID seconde = deposerRita("rita2@exemple.invalid");
            banc.deposer(AILLEURS, DemandesDAccesDEssai.saisie("Léa", "Roy", "lea@exemple.invalid",
                    LangueDeLInvitation.FRANCAIS));
            UUID rejetee = deposerRita("rita3@exemple.invalid");
            banc.gerer.rejeter(INFIRMIERE, rejetee, "doublon");

            Page<GererLesDemandesDAcces.VueDemande> page = banc.gerer.consulter(INFIRMIERE, new Pagination(0, 1));

            assertThat(page.total()).isEqualTo(2);
            assertThat(page.elements()).extracting(GererLesDemandesDAcces.VueDemande::identifiant)
                    .containsExactly(premiere.toString());
            GererLesDemandesDAcces.VueDemande vue = page.elements().getFirst();
            assertThat(vue).isEqualTo(new GererLesDemandesDAcces.VueDemande(premiere.toString(), "Rita", "Tremblay",
                    DemandesDAccesDEssai.NAISSANCE, "rita@exemple.invalid", PortailDeLUsagerDEssai.DEBUT,
                    PortailDeLUsagerDEssai.DEBUT.plus(Duration.ofDays(30)), "EN_ATTENTE"));
            assertThat(banc.gerer.consulter(INFIRMIERE, new Pagination(1, 1)).elements())
                    .extracting(GererLesDemandesDAcces.VueDemande::identifiant).containsExactly(seconde.toString());
        }

        @Test
        @DisplayName("refus par défaut : sans la permission d'inviter, ni lecture, ni acceptation, ni rejet")
        void refusParDefaut() {
            IdentifiantUsager rita = banc.inscrire(ICI, "Rita", "Tremblay", COURRIEL);
            UUID demande = deposerRita(COURRIEL);
            ContexteAutorisation usager = personnel(Role.ROLE_TS_USAGER);
            ContexteAutorisation systeme = ContexteAutorisation.systeme(ICI);

            assertThatThrownBy(() -> banc.gerer.consulter(usager, new Pagination(0, 25)))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> banc.gerer.consulter(systeme, new Pagination(0, 25)))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> banc.gerer.accepter(usager, rita, demande)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> banc.gerer.rejeter(usager, demande, "non")).isInstanceOf(AccesRefuse.class);
            aucunEffet(rita, demande);
        }

        @Test
        @DisplayName("l'intervenante rapproche la demande d'une fiche : l'invitation part au courriel de la fiche")
        void accepter() {
            IdentifiantUsager rita = banc.inscrire(ICI, "Rita", "Tremblay", COURRIEL);
            UUID demande = banc.deposer(ICI, DemandesDAccesDEssai.saisie("Rita", "Tremblay-Roy", "nouveau@exemple.invalid",
                    LangueDeLInvitation.FRANCAIS));

            VueInvitation vue = banc.gerer.accepter(INFIRMIERE, rita, demande);

            assertThat(vue.emisePar()).isEqualTo("inf.julie");
            assertThat(portail.courriels.remis.getFirst().destinataire()).isEqualTo(COURRIEL);
            assertThat(declarations(rita).getFirst().preuve().recueilliPar()).isEqualTo("inf.julie");
            assertThat(banc.lue(demande).suivi().traitement().traiteePar()).isEqualTo("inf.julie");
            assertThatThrownBy(() -> banc.gerer.accepter(INFIRMIERE, rita, demande))
                    .isInstanceOf(DemandeDAccesDejaTraitee.class);
        }

        @Test
        @DisplayName("fiche sans courriel, invitation déjà active : refus typé, aucun accord consigné")
        void accepterImpossible() {
            IdentifiantUsager sansCourriel = banc.inscrire(ICI, "Rita", "Tremblay", null);
            UUID demande = deposerRita(COURRIEL);

            assertThatThrownBy(() -> banc.gerer.accepter(INFIRMIERE, sansCourriel, demande))
                    .isInstanceOf(CoordonneeDeRemiseAbsente.class);
            aucunEffet(sansCourriel, demande);

            IdentifiantUsager rita = banc.inscrire(ICI, "Rita", "Tremblay", COURRIEL);
            banc.gerer.accepter(INFIRMIERE, rita, demande);
            UUID seconde = deposerRita(COURRIEL);
            assertThatThrownBy(() -> banc.gerer.accepter(INFIRMIERE, rita, seconde))
                    .isInstanceOf(InvitationDejaActive.class);
            assertThat(declarations(rita)).hasSize(1);
        }

        @Test
        @DisplayName("compte déjà ouvert sans accord « portail » : la réémission (US-645) est refusée, typée")
        void compteOuvert() {
            IdentifiantUsager rita = banc.inscrire(ICI, "Rita", "Tremblay", COURRIEL);
            portail.ouvrirLeCompteDeLUsager(rita);
            UUID demande = deposerRita(COURRIEL);

            assertThatThrownBy(() -> banc.gerer.accepter(INFIRMIERE, rita, demande))
                    .isInstanceOf(PortailNonConsenti.class);
            assertThat(portail.invitations.contenu).isEmpty();
        }

        @Test
        @DisplayName("une demande ou une fiche d'un autre établissement est introuvable")
        void cloisonnement() {
            IdentifiantUsager rita = banc.inscrire(ICI, "Rita", "Tremblay", COURRIEL);
            UUID demande = deposerRita(COURRIEL);
            UUID dAilleurs = banc.deposer(AILLEURS, DemandesDAccesDEssai.saisie("Léa", "Roy", "lea@exemple.invalid",
                    LangueDeLInvitation.FRANCAIS));
            IdentifiantUsager lea = banc.inscrire(AILLEURS, "Léa", "Roy", "lea@exemple.invalid");

            assertThatThrownBy(() -> banc.gerer.accepter(INFIRMIERE, rita, dAilleurs))
                    .isInstanceOf(DemandeDAccesIntrouvable.class);
            assertThatThrownBy(() -> banc.gerer.rejeter(INFIRMIERE, dAilleurs, "non"))
                    .isInstanceOf(DemandeDAccesIntrouvable.class);
            assertThatThrownBy(() -> banc.gerer.accepter(INFIRMIERE, lea, demande))
                    .hasMessage("Usager introuvable.");
            assertThatThrownBy(() -> banc.gerer.accepter(PortailDeLUsagerDEssai.personnelDAilleurs(), lea, demande))
                    .isInstanceOf(DemandeDAccesIntrouvable.class);
        }

        @Test
        @DisplayName("rejet : motif exigé, puis la demande quitte la file")
        void rejeter() {
            UUID demande = deposerRita(COURRIEL);

            assertThatThrownBy(() -> banc.gerer.rejeter(INFIRMIERE, demande, " "))
                    .isInstanceOf(DemandeDAccesInvalide.class);
            banc.gerer.rejeter(INFIRMIERE, demande, "Aucun dossier à ce nom");

            assertThat(banc.lue(demande).suivi().etat()).isEqualTo(EtatDeLaDemandeDAcces.REJETEE);
            assertThat(banc.lue(demande).suivi().traitement().motif().texte()).isEqualTo("Aucun dossier à ce nom");
            assertThat(banc.gerer.consulter(INFIRMIERE, new Pagination(0, 25)).total()).isZero();
        }

        @Test
        @DisplayName("l'acceptation par concordance exige une fiche qui concorde, dans l'établissement de la demande")
        void concordanceExigee() {
            IdentifiantUsager paul = banc.inscrire(ICI, "Paul", "Gagnon", COURRIEL);
            IdentifiantUsager rita = banc.inscrire(ICI, "Rita", "Tremblay", COURRIEL);
            DemandeDAccesAuPortail demande = banc.lue(deposerRita(COURRIEL));
            DemandeDAccesAuPortail dAilleurs = banc.lue(banc.deposer(AILLEURS, DemandesDAccesDEssai.saisie("Rita",
                    "Tremblay", COURRIEL, LangueDeLInvitation.FRANCAIS)));
            ContexteAutorisation systeme = ContexteAutorisation.systeme(ICI);

            assertThatThrownBy(() -> banc.gerer.accepterParConcordance(systeme, paul, demande))
                    .isInstanceOf(DemandeDAccesIntrouvable.class);
            assertThatThrownBy(() -> banc.gerer.accepterParConcordance(systeme, rita, dAilleurs))
                    .isInstanceOf(DemandeDAccesIntrouvable.class);
            assertThat(portail.invitations.contenu).isEmpty();
        }
    }

    @Nested
    @DisplayName("accord de la demande")
    class Accord {

        @Test
        @DisplayName("une finalité déjà accordée ne reçoit pas un second accord")
        void dejaAccorde() {
            IdentifiantUsager rita = banc.inscrire(ICI, "Rita", "Tremblay", COURRIEL);
            portail.declarerLePortail(rita, Nature.ACCORD);
            deposerRita(COURRIEL);

            banc.traiter.traiter(ICI);

            assertThat(declarations(rita)).hasSize(1);
            assertThat(portail.invitations.contenu).hasSize(1);
        }

        @Test
        @DisplayName("moyen de la demande retiré du référentiel : refus typé, la demande attend")
        void moyenAbsent() {
            IdentifiantUsager rita = banc.inscrire(ICI, "Rita", "Tremblay", COURRIEL);
            portail.referentiels.desactiver(ICI, FinaliteDeConsentement.REFERENTIEL_DU_MOYEN, portail.referentiels
                    .valeur(ICI, FinaliteDeConsentement.REFERENTIEL_DU_MOYEN, AccordDeLaDemandeParFinalite.MOYEN));
            UUID demande = deposerRita(COURRIEL);

            assertThatThrownBy(() -> banc.gerer.accepter(INFIRMIERE, rita, demande))
                    .isInstanceOf(MoyenDeLaDemandeAbsent.class).hasMessageContaining("rétablissez-le");
            aucunEffet(rita, demande);
        }

        @Test
        @DisplayName("aucune finalité ne gouverne le portail : refus typé")
        void finaliteAbsente() {
            IdentifiantUsager rita = banc.inscrire(ICI, "Rita", "Tremblay", COURRIEL);
            portail.referentiels.modifierAttribut(ICI, FinaliteDeConsentement.REFERENTIEL,
                    portail.referentiels.valeur(ICI, FinaliteDeConsentement.REFERENTIEL, "PORTAIL"),
                    FinaliteDeConsentement.ATTRIBUT_TRAITEMENT, FinaliteDeConsentement.AUCUN_TRAITEMENT);
            UUID demande = deposerRita(COURRIEL);

            assertThatThrownBy(() -> banc.gerer.accepter(INFIRMIERE, rita, demande))
                    .isInstanceOf(FinalitePortailAbsente.class);
        }
    }

    @Nested
    @DisplayName("établissements et paramètre")
    class Reglages {

        @Test
        @DisplayName("seuls les établissements en service, par nom; un code inconnu ou hors service ne mène nulle part")
        void etablissements() {
            java.util.Map<String, Etablissement> registre = new java.util.LinkedHashMap<>();
            registre.put("B", Etablissement.inscrire(ICI, "CISSS B", "exploitation", PortailDeLUsagerDEssai.DEBUT));
            registre.put("A", Etablissement.inscrire(AILLEURS, "CISSS A", "exploitation", PortailDeLUsagerDEssai.DEBUT));
            registre.put("P", Etablissement.preparer(new ca.vinaitsolution.telesoin.domain.partage
                    .IdentifiantEtablissement("PREP"), "CISSS P", "exploitation", PortailDeLUsagerDEssai.DEBUT));
            EtablissementsDesDemandesDAcces etablissements = new EtablissementsDesDemandesDAcces(new DepotEtablissements() {
                @Override
                public List<Etablissement> tous() {
                    return List.copyOf(registre.values());
                }

                @Override
                public Optional<Etablissement> parIdentifiant(
                        ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement identifiant) {
                    return Optional.empty();
                }

                @Override
                public void enregistrer(Etablissement etablissement) {
                    registre.put(etablissement.identifiant().code(), etablissement);
                }
            });

            assertThat(etablissements.enService()).containsExactly(
                    new EtablissementsDesDemandesDAcces.VueEtablissement(AILLEURS.code(), "CISSS A"),
                    new EtablissementsDesDemandesDAcces.VueEtablissement(ICI.code(), "CISSS B"));
            assertThat(etablissements.enServiceSous(ICI.code())).contains(ICI);
            assertThat(etablissements.enServiceSous("PREP")).isEmpty();
            assertThat(etablissements.enServiceSous("INCONNU")).isEmpty();
            assertThat(etablissements.enServiceSous(null)).isEmpty();
        }

        @Test
        @DisplayName("le délai de la file : 30 jours par défaut, réglable de 1 à 365 (DYN-05)")
        void delai() {
            Clock horloge = Clock.fixed(PortailDeLUsagerDEssai.DEBUT, ZoneOffset.UTC);
            ParametresDEssai depot = new ParametresDEssai(horloge);
            DelaiDesDemandesDAccesParParametre parametre = new DelaiDesDemandesDAccesParParametre(
                    new ParametresDEtablissement(CatalogueDesModules.constituer(List.of(DescripteurDeModule.declarer(
                            DelaiDesDemandesDAccesParParametre.MODULE, "1", Set.of(), Set.of("usager"), false)
                            .avecParametres(DelaiDesDemandesDAccesParParametre.champ()))), depot, horloge));

            assertThat(parametre.retenu(ICI)).isEqualTo(DelaiDesDemandesDAcces.parDefaut());
            assertThat(DelaiDesDemandesDAccesParParametre.champ().defaut()).isEqualTo("30");

            depot.avec(ICI, DelaiDesDemandesDAccesParParametre.MODULE, DelaiDesDemandesDAccesParParametre.PARAMETRE,
                    "90");

            assertThat(parametre.retenu(ICI)).isEqualTo(new DelaiDesDemandesDAcces(90));
            assertThat(Map.of()).isEmpty();
        }
    }
}
