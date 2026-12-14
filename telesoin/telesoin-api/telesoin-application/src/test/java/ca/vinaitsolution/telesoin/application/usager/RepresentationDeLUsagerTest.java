package ca.vinaitsolution.telesoin.application.usager;

import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.personnel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DemandesDAccesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.consentement.RepresentationParentaleApresLeSeuil;
import ca.vinaitsolution.telesoin.domain.consentement.SeuilDAge;
import ca.vinaitsolution.telesoin.domain.consentement.UsagerInapte;
import ca.vinaitsolution.telesoin.domain.consentement.UsagerSousLeSeuilDAge;
import ca.vinaitsolution.telesoin.domain.identite.MotifDeSuspension;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.usager.AucuneInaptitudeEnVigueur;
import ca.vinaitsolution.telesoin.domain.usager.CompteDeProcheIntrouvable;
import ca.vinaitsolution.telesoin.domain.usager.EcheanceDeRevueInvalide;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLaRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.InaptitudeDejaConsignee;
import ca.vinaitsolution.telesoin.domain.usager.MotifDeFinDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.PieceJustificativeExigee;
import ca.vinaitsolution.telesoin.domain.usager.PolitiqueDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.RepresentantDejaDesigne;
import ca.vinaitsolution.telesoin.domain.usager.Representation;
import ca.vinaitsolution.telesoin.domain.usager.RepresentationIntrouvable;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Représentation, inaptitude et mineur (US-646, ADR-0263)")
class RepresentationDeLUsagerTest {

    private static final String MOT_DE_PASSE = "un mot de passe assez long";
    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 12, 12);

    private final PortailDeLUsagerDEssai banc = new PortailDeLUsagerDEssai();
    private final ContexteAutorisation infirmiere = personnel(Role.ROLE_TS_INTERVENANT);

    private DesignerUnRepresentant.CommandeTitre titre(String qualite, LocalDate echeance) {
        return new DesignerUnRepresentant.CommandeTitre(banc.qualite(qualite), "Jugement de tutelle", "500-14-000123",
                echeance);
    }

    private DesignerUnRepresentant.CommandeTitre sansPiece(String qualite) {
        return new DesignerUnRepresentant.CommandeTitre(banc.qualite(qualite), " ", null, null);
    }

    private DesignerUnRepresentant.Designation designerMarc(IdentifiantUsager usager, String qualite) {
        return banc.designer.designer(infirmiere, usager, new DesignerUnRepresentant.CommandeDesignation(
                "marc.boucher", titre(qualite, null)));
    }

    private Representation laSeule(IdentifiantUsager usager) {
        List<Representation> deLaFiche = banc.representations.deLaFiche(infirmiere, usager);
        assertThat(deLaFiche).hasSize(1);
        return deLaFiche.get(0);
    }

    private Consentement consentement(String identifiant) {
        return banc.consentements.parIdentifiant(infirmiere, UUID.fromString(identifiant)).orElseThrow();
    }

    private boolean marcAccede(IdentifiantUsager usager) {
        ContexteAutorisation marc = new ContexteAutorisation("marc.boucher", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_PROCHE));
        return AccesAuDossier.admet(marc, usager, AccesAuDossier.Action.SAISIR_UNE_MESURE,
                banc.consentements.deLUsager(infirmiere, usager), banc.maintenant.get());
    }

    @Nested
    @DisplayName("Désigner un représentant par son compte")
    class ParSonCompte {

        @Test
        @DisplayName("accorde un consentement de portée « représentation » et retient la qualité, la pièce, l'échéance")
        void designe() {
            DesignerUnRepresentant.Designation designation = designerMarc(banc.rita, "TUTEUR");

            Representation representation = laSeule(banc.rita);
            assertThat(representation.identifiant().toString()).isEqualTo(designation.representation());
            assertThat(representation.nom()).isEqualTo("Marc Boucher");
            assertThat(representation.echeanceDeRevue()).isEqualTo(AUJOURDHUI.plusMonths(12));
            assertThat(representation.piece()).isPresent();
            assertThat(representation.etatLe(AUJOURDHUI, 30)).isEqualTo(EtatDeLaRepresentation.EN_VIGUEUR);
            assertThat(consentement(designation.consentement()).portee().representation()).isTrue();
            assertThat(marcAccede(banc.rita)).isTrue();
        }

        @Test
        @DisplayName("remplace le consentement plus étroit que le proche tenait, sans l'effacer")
        void remplace() {
            UUID lie = banc.lier.lier(infirmiere, banc.rita, new LierUnProche.CommandeLiaison("marc.boucher", true,
                    false, false));

            designerMarc(banc.rita, "TUTEUR");

            Consentement ancien = consentement(lie.toString());
            assertThat(ancien.revoqueA()).isPresent();
            assertThat(ancien.motifRevocation()).contains(DesignerUnRepresentant.MOTIF_DE_REMPLACEMENT);
            assertThat(banc.consentements.deLUsager(infirmiere, banc.rita)).hasSize(2);
        }

        @Test
        @DisplayName("ne désigne pas deux fois le même compte")
        void pasDeuxFois() {
            designerMarc(banc.rita, "TUTEUR");

            assertThatThrownBy(() -> designerMarc(banc.rita, "MANDATAIRE")).isInstanceOf(RepresentantDejaDesigne.class);
        }

        @Test
        @DisplayName("une représentation terminée ne fait pas obstacle à une nouvelle désignation du même compte")
        void apresLaFin() {
            UUID premiere = UUID.fromString(designerMarc(banc.rita, "TUTEUR").representation());
            banc.tenir.mettreFin(infirmiere, banc.rita, premiere);

            designerMarc(banc.rita, "MANDATAIRE");

            assertThat(banc.representations.deLaFiche(infirmiere, banc.rita)).hasSize(2)
                    .filteredOn(Representation::estEnVigueur).hasSize(1);
            assertThat(marcAccede(banc.rita)).isTrue();
        }

        @Test
        @DisplayName("un consentement déjà révoqué du proche n'est pas révoqué une seconde fois")
        void dejaRevoque() {
            UUID lie = banc.lier.lier(infirmiere, banc.rita, new LierUnProche.CommandeLiaison("marc.boucher", true,
                    false, false));
            Consentement retire = consentement(lie.toString());
            retire.revoquer("retiré par l'usager", banc.maintenant.get());
            banc.consentements.enregistrer(retire);
            banc.avancer(Duration.ofMinutes(5));

            designerMarc(banc.rita, "TUTEUR");

            assertThat(consentement(lie.toString()).motifRevocation()).contains("retiré par l'usager");
        }

        @Test
        @DisplayName("ne désigne qu'un compte actif de proche de l'établissement")
        void compteDeProche() {
            banc.ouvrirUnCompte("inf.roy", "Infirmière Roy", Role.ROLE_TS_INTERVENANT, true);
            banc.ouvrirUnCompte("paul.inactif", "Paul Inactif", Role.ROLE_TS_PROCHE, false);

            for (String compte : List.of("inf.roy", "paul.inactif", "inconnu")) {
                assertThatThrownBy(() -> banc.designer.designer(infirmiere, banc.rita,
                        new DesignerUnRepresentant.CommandeDesignation(compte, titre("TUTEUR", null))))
                        .isInstanceOf(CompteDeProcheIntrouvable.class);
            }
        }

        @Test
        @DisplayName("exige la pièce que la qualité exige; le proche aidant désigné s'en passe")
        void piece() {
            assertThatThrownBy(() -> banc.designer.designer(infirmiere, banc.rita,
                    new DesignerUnRepresentant.CommandeDesignation("marc.boucher", sansPiece("MANDATAIRE"))))
                    .isInstanceOf(PieceJustificativeExigee.class);
            assertThat(banc.representations.contenu).isEmpty();
            assertThat(banc.consentements.deLUsager(infirmiere, banc.rita)).isEmpty();

            banc.designer.designer(infirmiere, banc.rita, new DesignerUnRepresentant.CommandeDesignation(
                    "julie.boucher", sansPiece("PROCHE_AIDANT")));
            assertThat(laSeule(banc.rita).piece()).isEmpty();
        }

        @Test
        @DisplayName("retient l'échéance saisie, et refuse une échéance passée")
        void echeance() {
            banc.designer.designer(infirmiere, banc.rita, new DesignerUnRepresentant.CommandeDesignation(
                    "marc.boucher", titre("TUTEUR", AUJOURDHUI.plusMonths(6))));
            assertThat(laSeule(banc.rita).echeanceDeRevue()).isEqualTo(AUJOURDHUI.plusMonths(6));

            assertThatThrownBy(() -> banc.designer.designer(infirmiere, banc.rita,
                    new DesignerUnRepresentant.CommandeDesignation("julie.boucher",
                            titre("TUTEUR", AUJOURDHUI.minusDays(1)))))
                    .isInstanceOf(EcheanceDeRevueInvalide.class);
        }

        @Test
        @DisplayName("est refusé à qui n'a pas la permission de lier un proche")
        void permission() {
            ContexteAutorisation usager = new ContexteAutorisation(banc.rita.toString(), ICI, Set.of(),
                    EnumSet.of(Role.ROLE_TS_USAGER));

            assertThatThrownBy(() -> banc.designer.designer(usager, banc.rita,
                    new DesignerUnRepresentant.CommandeDesignation("marc.boucher", titre("TUTEUR", null))))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("l'autorité parentale d'un usager au-delà du seuil : admise si l'établissement maintient l'accès")
        void autoriteParentale() {
            designerMarc(banc.rita, "AUTORITE_PARENTALE");
            banc.politique.set(new PolitiqueDeRepresentation(SeuilDAge.parDefaut(), 12, 30, false, true));

            assertThatThrownBy(() -> banc.designer.designer(infirmiere, banc.rita,
                    new DesignerUnRepresentant.CommandeDesignation("julie.boucher", titre("AUTORITE_PARENTALE",
                            null)))).isInstanceOf(RepresentationParentaleApresLeSeuil.class);
        }
    }

    @Nested
    @DisplayName("Inviter un nouveau représentant")
    class ParInvitation {

        private DesignerUnRepresentant.InvitationDuRepresentant inviter(DesignerUnRepresentant.CommandeTitre titre) {
            return banc.designer.inviter(infirmiere, banc.rita, new DesignerUnRepresentant.CommandeInvitation(
                    "Paul Roy", titre, CommandeDeRemise.EN_PERSONNE));
        }

        @Test
        @DisplayName("la représentation attend l'activation, qui la lie au compte et à son consentement")
        void activation() {
            DesignerUnRepresentant.InvitationDuRepresentant invitee = inviter(titre("MANDATAIRE", null));
            assertThat(invitee.invitation().invitation().nature()).isEqualTo(NatureDInvitation.PROCHE);
            assertThat(invitee.invitation().codeDeRemise()).isNotBlank();
            assertThat(laSeule(banc.rita).etatLe(AUJOURDHUI, 30))
                    .isEqualTo(EtatDeLaRepresentation.EN_ATTENTE_DE_L_ACTIVATION);

            ActiverLeCompteDuPortail.CompteActive active = banc.activer.activer(new ActiverLeCompteDuPortail.Demande(
                    invitee.invitation().lienDActivation().substring(InviterAuPortail.ADRESSE_D_ACTIVATION.length()),
                    invitee.invitation().codeDeRemise(), LocalDate.of(1948, 5, 31), MOT_DE_PASSE));

            Representation liee = laSeule(banc.rita);
            assertThat(liee.lien().compte()).contains(active.identifiant());
            assertThat(liee.etatLe(AUJOURDHUI, 30)).isEqualTo(EtatDeLaRepresentation.EN_VIGUEUR);
            assertThat(consentement(liee.lien().consentement().orElseThrow().toString()).portee().representation())
                    .isTrue();
        }

        @Test
        @DisplayName("un titre refusé n'émet aucune invitation")
        void titreRefuse() {
            assertThatThrownBy(() -> inviter(titre("TUTEUR", AUJOURDHUI))).isInstanceOf(EcheanceDeRevueInvalide.class);
            assertThatThrownBy(() -> inviter(sansPiece("TUTEUR"))).isInstanceOf(PieceJustificativeExigee.class);

            assertThat(banc.invitations.contenu).isEmpty();
            assertThat(banc.representations.contenu).isEmpty();
        }

        @Test
        @DisplayName("y mettre fin avant l'activation révoque l'invitation")
        void finAvantActivation() {
            DesignerUnRepresentant.InvitationDuRepresentant invitee = inviter(titre("MANDATAIRE", null));

            banc.tenir.mettreFin(infirmiere, banc.rita, UUID.fromString(invitee.representation()));

            assertThat(banc.invitations.contenu.get(0).etatA(banc.maintenant.get()))
                    .isEqualTo(EtatDeLInvitation.REVOQUEE);
            assertThat(laSeule(banc.rita).fin().orElseThrow().motif())
                    .isEqualTo(MotifDeFinDeRepresentation.RETRAIT_PAR_L_EQUIPE);
        }

        @Test
        @DisplayName("y mettre fin après l'échéance de l'invitation la laisse échue, sans la révoquer")
        void finApresLEcheance() {
            DesignerUnRepresentant.InvitationDuRepresentant invitee = inviter(titre("MANDATAIRE", null));
            banc.avancer(Duration.ofDays(30));

            banc.tenir.mettreFin(infirmiere, banc.rita, UUID.fromString(invitee.representation()));

            assertThat(banc.invitations.contenu.get(0).etatA(banc.maintenant.get())).isEqualTo(EtatDeLInvitation.ECHUE);
            assertThat(laSeule(banc.rita).estEnVigueur()).isFalse();
        }

        @Test
        @DisplayName("un proche ordinaire activé ne lie aucune représentation")
        void procheOrdinaire() {
            InviterAuPortail.InvitationRemise remise = banc.inviter.inviterUnProche(infirmiere, banc.rita,
                    new InviterAuPortail.CommandeProche("Hélène Côté", true, false, false), CommandeDeRemise.EN_PERSONNE);
            banc.activer.activer(new ActiverLeCompteDuPortail.Demande(
                    remise.lienDActivation().substring(InviterAuPortail.ADRESSE_D_ACTIVATION.length()),
                    remise.codeDeRemise(), LocalDate.of(1948, 5, 31), MOT_DE_PASSE));

            assertThat(banc.representations.contenu).isEmpty();
        }
    }

    @Nested
    @DisplayName("Tenir la représentation")
    class Tenir {

        @Test
        @DisplayName("la revue remplace la pièce et l'échéance")
        void revue() {
            UUID identifiant = UUID.fromString(designerMarc(banc.rita, "TUTEUR").representation());

            banc.tenir.reviser(infirmiere, banc.rita, identifiant, new DesignerUnRepresentant.CommandeTitre(
                    banc.qualite("TUTEUR"), "Jugement révisé", "500-14-000999", AUJOURDHUI.plusMonths(24)));

            Representation revue = laSeule(banc.rita);
            assertThat(revue.echeanceDeRevue()).isEqualTo(AUJOURDHUI.plusMonths(24));
            assertThat(revue.piece().orElseThrow().reference()).isEqualTo("500-14-000999");
            assertThat(revue.derniereRevue().orElseThrow().par()).isEqualTo("inf.julie");
        }

        @Test
        @DisplayName("y mettre fin révoque le consentement : le représentant n'accède plus")
        void fin() {
            UUID identifiant = UUID.fromString(designerMarc(banc.rita, "TUTEUR").representation());
            banc.avancer(Duration.ofMinutes(5));

            banc.tenir.mettreFin(infirmiere, banc.rita, identifiant);

            assertThat(marcAccede(banc.rita)).isFalse();
            assertThat(laSeule(banc.rita).estEnVigueur()).isFalse();
            assertThatThrownBy(() -> banc.tenir.mettreFin(infirmiere, banc.rita, identifiant))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une représentation d'une autre fiche, ou inconnue, est introuvable")
        void introuvable() {
            UUID identifiant = UUID.fromString(designerMarc(banc.rita, "TUTEUR").representation());
            IdentifiantUsager autre = banc.inscrire(ICI, "Gagnon", "Paul");

            assertThatThrownBy(() -> banc.tenir.mettreFin(infirmiere, autre, identifiant))
                    .isInstanceOf(RepresentationIntrouvable.class);
            assertThatThrownBy(() -> banc.tenir.reviser(infirmiere, banc.rita, UUID.randomUUID(),
                    titre("TUTEUR", null))).isInstanceOf(RepresentationIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("L'inaptitude consignée à la fiche")
    class Inaptitude {

        private void consigner(IdentifiantUsager usager) {
            banc.inaptitude.consigner(infirmiere, usager, new ConsignerLInaptitude.CommandeInaptitude(
                    AUJOURDHUI.minusDays(2), "Tutelle au majeur, jugement du 2026-11-02"));
        }

        @Test
        @DisplayName("bloque l'invitation de l'usager, et sa réémission")
        void bloqueLInvitation() {
            banc.declarerLePortail(banc.rita, Nature.ACCORD);
            consigner(banc.rita);

            assertThatThrownBy(() -> banc.inviter.inviterLUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE))
                    .isInstanceOf(UsagerInapte.class);
            assertThatThrownBy(() -> banc.inviter.reemettreALUsager(infirmiere, banc.rita,
                    CommandeDeRemise.EN_PERSONNE)).isInstanceOf(UsagerInapte.class);
        }

        @Test
        @DisplayName("suspend le compte de l'usager et révoque son invitation, mais garde celles des proches")
        void suspend() {
            banc.declarerLePortail(banc.rita, Nature.ACCORD);
            banc.ouvrirLeCompteDeLUsager(banc.rita);
            banc.inviter.reemettreALUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE);
            banc.designer.inviter(infirmiere, banc.rita, new DesignerUnRepresentant.CommandeInvitation("Paul Roy",
                    titre("TUTEUR", null), CommandeDeRemise.EN_PERSONNE));

            consigner(banc.rita);

            assertThat(banc.comptes.parIdentifiantDeConnexion("u7kq-3mpx-9w").orElseThrow().estActif()).isFalse();
            assertThat(banc.suspensions.enVigueurDuCompte(infirmiere, "u7kq-3mpx-9w"))
                    .extracting(suspension -> suspension.motif()).containsExactly(MotifDeSuspension.INAPTITUDE);
            assertThat(banc.invitations.contenu).extracting(invitation -> invitation.nature() + ":"
                    + invitation.etatA(banc.maintenant.get()))
                    .containsExactlyInAnyOrder("USAGER:REVOQUEE", "PROCHE:ACTIVE");
        }

        @Test
        @DisplayName("ne se consigne pas deux fois; se lève, ce qui lève la suspension et rouvre l'invitation")
        void leve() {
            banc.declarerLePortail(banc.rita, Nature.ACCORD);
            banc.ouvrirLeCompteDeLUsager(banc.rita);
            consigner(banc.rita);
            assertThatThrownBy(() -> consigner(banc.rita)).isInstanceOf(InaptitudeDejaConsignee.class);

            banc.inaptitude.lever(infirmiere, banc.rita);

            assertThat(banc.comptes.parIdentifiantDeConnexion("u7kq-3mpx-9w").orElseThrow().estActif()).isTrue();
            assertThat(banc.inaptitudes.enVigueur(infirmiere, banc.rita)).isEmpty();
            assertThatThrownBy(() -> banc.inaptitude.lever(infirmiere, banc.rita))
                    .isInstanceOf(AucuneInaptitudeEnVigueur.class);
        }

        @Test
        @DisplayName("ferme aussi l'accord de la demande d'accès de l'usager")
        void demandeDAcces() {
            DemandesDAccesDEssai demandes = new DemandesDAccesDEssai();
            IdentifiantUsager rita = demandes.portail.inscrireAvecCoordonnees(null, "rita@exemple.invalid");
            demandes.portail.inaptitude.consigner(infirmiere, rita, new ConsignerLInaptitude.CommandeInaptitude(
                    AUJOURDHUI, "Évaluation de l'inaptitude"));
            demandes.portail.declarerLePortail(rita, Nature.ACCORD);

            assertThatThrownBy(() -> demandes.accorder.accorder(infirmiere,
                    demandes.portail.usagers.parIdentifiant(infirmiere, rita).orElseThrow(), null))
                    .isInstanceOf(UsagerInapte.class);
        }
    }

    @Nested
    @DisplayName("Le mineur")
    class Mineur {

        @Test
        @DisplayName("sous le seuil, l'usager n'est pas invité : son parent l'est, comme représentant")
        void sousLeSeuil() {
            IdentifiantUsager leo = banc.inscrireNeLe(AUJOURDHUI.minusYears(10), "Boucher", "Léo");
            banc.declarerLePortail(leo, Nature.ACCORD);

            assertThatThrownBy(() -> banc.inviter.inviterLUsager(infirmiere, leo, CommandeDeRemise.EN_PERSONNE))
                    .isInstanceOf(UsagerSousLeSeuilDAge.class);
            designerMarc(leo, "AUTORITE_PARENTALE");
            assertThat(marcAccede(leo)).isTrue();
        }

        @Test
        @DisplayName("le seuil est celui de l'établissement")
        void seuilParametre() {
            IdentifiantUsager leo = banc.inscrireNeLe(AUJOURDHUI.minusYears(13), "Boucher", "Léo");
            banc.declarerLePortail(leo, Nature.ACCORD);
            banc.politique.set(new PolitiqueDeRepresentation(new SeuilDAge(12), 12, 30, true, true));

            assertThat(banc.inviter.inviterLUsager(infirmiere, leo, CommandeDeRemise.EN_PERSONNE).codeDeRemise())
                    .isNotBlank();
        }
    }

    @Nested
    @DisplayName("La carte au dossier")
    class Carte {

        @Test
        @DisplayName("dit l'âge, le seuil, l'inaptitude et son historique, les représentants et l'échéance proposée")
        void carte() {
            banc.inaptitude.consigner(infirmiere, banc.rita, new ConsignerLInaptitude.CommandeInaptitude(
                    AUJOURDHUI.minusDays(30), "Première évaluation"));
            banc.inaptitude.lever(infirmiere, banc.rita);
            banc.avancer(Duration.ofMinutes(1));
            banc.inaptitude.consigner(infirmiere, banc.rita, new ConsignerLInaptitude.CommandeInaptitude(
                    AUJOURDHUI, "Tutelle au majeur"));
            designerMarc(banc.rita, "TUTEUR");
            UUID fin = UUID.fromString(banc.designer.designer(infirmiere, banc.rita,
                    new DesignerUnRepresentant.CommandeDesignation("julie.boucher", sansPiece("PROCHE_AIDANT")))
                    .representation());
            banc.tenir.mettreFin(infirmiere, banc.rita, fin);

            ConsulterLaRepresentation.VueRepresentation vue = banc.consulterLaRepresentation.consulter(infirmiere,
                    banc.rita);

            assertThat(vue.age()).isEqualTo(78);
            assertThat(vue.seuil()).isEqualTo(14);
            assertThat(vue.sousLeSeuil()).isFalse();
            assertThat(vue.inaptitude().precision()).isEqualTo("Tutelle au majeur");
            assertThat(vue.inaptitude().leveePar()).isNull();
            assertThat(vue.inaptitudesLevees()).extracting(ConsulterLaRepresentation.VueInaptitude::leveePar)
                    .containsExactly("inf.julie");
            assertThat(vue.representants()).extracting(ConsulterLaRepresentation.VueRepresentant::etat)
                    .containsExactlyInAnyOrder(EtatDeLaRepresentation.EN_VIGUEUR, EtatDeLaRepresentation.TERMINEE);
            ConsulterLaRepresentation.VueRepresentant terminee = vue.representants().stream()
                    .filter(representant -> representant.etat() == EtatDeLaRepresentation.TERMINEE).findFirst()
                    .orElseThrow();
            assertThat(terminee.piece()).isNull();
            assertThat(terminee.motifDeFin()).isEqualTo(MotifDeFinDeRepresentation.RETRAIT_PAR_L_EQUIPE);
            assertThat(terminee.gestes().finPar()).isEqualTo("inf.julie");
            assertThat(vue.echeanceProposee()).isEqualTo(AUJOURDHUI.plusMonths(12));
            assertThat(vue.regles()).isEqualTo(new ConsulterLaRepresentation.Regles(12, 30, true, true));
        }

        @Test
        @DisplayName("est refusée à qui n'a pas la permission d'inviter")
        void permission() {
            ContexteAutorisation proche = new ContexteAutorisation("marc.boucher", ICI, Set.of(),
                    EnumSet.of(Role.ROLE_TS_PROCHE));

            assertThatThrownBy(() -> banc.consulterLaRepresentation.consulter(proche, banc.rita))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Le traitement quotidien")
    class Traitement {

        @Test
        @DisplayName("avise l'équipe une fois, dans le préavis de revue")
        void avisDeRevue() {
            designerMarc(banc.rita, "TUTEUR");
            assertThat(banc.traiterLesRepresentations.traiter(ICI)).isEqualTo(
                    new TraiterLesRepresentations.Bilan(0, 0, 0));

            banc.avancer(Duration.ofDays(365 - 30));

            assertThat(banc.traiterLesRepresentations.traiter(ICI)).isEqualTo(
                    new TraiterLesRepresentations.Bilan(1, 0, 0));
            assertThat(banc.traiterLesRepresentations.traiter(ICI)).isEqualTo(
                    new TraiterLesRepresentations.Bilan(0, 0, 0));
            assertThat(banc.avis).singleElement().satisfies(avis -> {
                assertThat(avis.nature()).isEqualTo(AvisALEquipe.Nature.REVUE_A_FAIRE);
                assertThat(avis.usager()).isEqualTo(banc.rita);
                assertThat(avis.porteurDeSecours()).isEqualTo("inf.julie");
            });
        }

        @Test
        @DisplayName("met fin à la représentation échue sans revue : le consentement est révoqué")
        void echue() {
            designerMarc(banc.rita, "TUTEUR");
            banc.avancer(Duration.ofDays(366));

            assertThat(banc.traiterLesRepresentations.traiter(ICI)).isEqualTo(
                    new TraiterLesRepresentations.Bilan(0, 1, 0));

            assertThat(laSeule(banc.rita).fin().orElseThrow().motif())
                    .isEqualTo(MotifDeFinDeRepresentation.ECHEANCE_DE_REVUE_DEPASSEE);
            assertThat(marcAccede(banc.rita)).isFalse();
            assertThat(banc.avis).extracting(AvisALEquipe.Avis::nature)
                    .containsExactly(AvisALEquipe.Nature.REPRESENTATION_ECHUE);
        }

        @Test
        @DisplayName("garde la représentation échue si l'établissement maintient l'accès, et avise une fois")
        void echueMaintenue() {
            designerMarc(banc.rita, "TUTEUR");
            banc.politique.set(new PolitiqueDeRepresentation(SeuilDAge.parDefaut(), 12, 30, true, false));
            banc.avancer(Duration.ofDays(366));

            assertThat(banc.traiterLesRepresentations.traiter(ICI)).isEqualTo(
                    new TraiterLesRepresentations.Bilan(1, 0, 0));
            assertThat(marcAccede(banc.rita)).isTrue();
        }

        @Test
        @DisplayName("au seuil d'âge : avise l'équipe, maintient l'accès du parent par défaut, sans basculer")
        void seuilMaintenu() {
            IdentifiantUsager leo = banc.inscrireNeLe(AUJOURDHUI.minusYears(14).plusDays(3), "Boucher", "Léo");
            designerMarc(leo, "AUTORITE_PARENTALE");
            designerJulie(leo, "TUTEUR");
            assertThat(banc.traiterLesRepresentations.traiter(ICI)).isEqualTo(
                    new TraiterLesRepresentations.Bilan(0, 0, 0));

            banc.avancer(Duration.ofDays(3));

            assertThat(banc.traiterLesRepresentations.traiter(ICI)).isEqualTo(
                    new TraiterLesRepresentations.Bilan(0, 0, 1));
            assertThat(banc.traiterLesRepresentations.traiter(ICI)).isEqualTo(
                    new TraiterLesRepresentations.Bilan(0, 0, 0));
            assertThat(marcAccede(leo)).isTrue();
            assertThat(banc.avis).extracting(AvisALEquipe.Avis::nature)
                    .containsExactly(AvisALEquipe.Nature.SEUIL_D_AGE_ATTEINT);
        }

        @Test
        @DisplayName("au seuil d'âge : met fin à l'autorité parentale si l'établissement ne maintient pas l'accès")
        void seuilRetire() {
            IdentifiantUsager leo = banc.inscrireNeLe(AUJOURDHUI.minusYears(14).plusDays(1), "Boucher", "Léo");
            designerMarc(leo, "AUTORITE_PARENTALE");
            banc.politique.set(new PolitiqueDeRepresentation(SeuilDAge.parDefaut(), 12, 30, false, true));
            banc.avancer(Duration.ofDays(1));

            assertThat(banc.traiterLesRepresentations.traiter(ICI)).isEqualTo(
                    new TraiterLesRepresentations.Bilan(0, 1, 1));
            assertThat(marcAccede(leo)).isFalse();
            assertThat(laSeule(leo).fin().orElseThrow().motif()).isEqualTo(MotifDeFinDeRepresentation.SEUIL_D_AGE_ATTEINT);
        }

        @Test
        @DisplayName("ne décide rien du parent d'un usager encore sous le seuil")
        void encoreSousLeSeuil() {
            IdentifiantUsager leo = banc.inscrireNeLe(AUJOURDHUI.minusYears(10), "Boucher", "Léo");
            designerMarc(leo, "AUTORITE_PARENTALE");
            banc.avancer(Duration.ofDays(1));

            assertThat(banc.traiterLesRepresentations.traiter(ICI)).isEqualTo(
                    new TraiterLesRepresentations.Bilan(0, 0, 0));
            assertThat(laSeule(leo).avis().seuilLe()).isEmpty();
        }

        @Test
        @DisplayName("ne décide rien d'une représentation qui attend l'activation, ni d'une fiche disparue")
        void attenteEtFicheDisparue() {
            banc.designer.inviter(infirmiere, banc.rita, new DesignerUnRepresentant.CommandeInvitation("Paul Roy",
                    titre("TUTEUR", null), CommandeDeRemise.EN_PERSONNE));
            IdentifiantUsager leo = banc.inscrireNeLe(AUJOURDHUI.minusYears(15), "Boucher", "Léo");
            designerMarc(leo, "AUTORITE_PARENTALE");
            banc.usagers.contenu.removeIf(fiche -> fiche.identifiant().equals(leo));
            banc.avancer(Duration.ofDays(1));

            assertThat(banc.traiterLesRepresentations.traiter(ICI)).isEqualTo(
                    new TraiterLesRepresentations.Bilan(0, 0, 0));
            assertThat(laSeule(leo).avis().seuilLe()).isEmpty();
            assertThat(laSeule(leo).estEnVigueur()).isTrue();
        }

        private void designerJulie(IdentifiantUsager usager, String qualite) {
            banc.designer.designer(infirmiere, usager, new DesignerUnRepresentant.CommandeDesignation(
                    "julie.boucher", titre(qualite, null)));
        }
    }

    @Nested
    @DisplayName("Les paramètres DYN-05")
    class Parametres {

        @Test
        @DisplayName("valent leurs défauts documentés, et ce que l'établissement fixe")
        void parametres() {
            Clock horloge = Clock.fixed(PortailDeLUsagerDEssai.DEBUT, ZoneOffset.UTC);
            ParametresDEssai depot = new ParametresDEssai(horloge);
            ReglesDeLaRepresentationParParametres regles = new ReglesDeLaRepresentationParParametres(
                    new ParametresDEtablissement(CatalogueDesModules.constituer(List.of(DescripteurDeModule
                            .declarer("usager", "1", Set.of(), Set.of("usager"), false)
                            .avecParametres(ReglesDeLaRepresentationParParametres.champs()
                                    .toArray(ChampDeConfiguration[]::new)))), depot, horloge));

            assertThat(regles.retenue(ICI)).isEqualTo(PolitiqueDeRepresentation.parDefaut());
            assertThat(ReglesDeLaRepresentationParParametres.champs()).extracting(ChampDeConfiguration::defaut)
                    .containsExactly("14", "12", "30", "true", "true");

            depot.avec(ICI, "usager", ReglesDeLaRepresentationParParametres.SEUIL, "16");
            depot.avec(ICI, "usager", ReglesDeLaRepresentationParParametres.DELAI_DE_REVUE, "24");
            depot.avec(ICI, "usager", ReglesDeLaRepresentationParParametres.PREAVIS_DE_REVUE, "60");
            depot.avec(ICI, "usager", ReglesDeLaRepresentationParParametres.ACCES_DU_PARENT, "false");
            depot.avec(ICI, "usager", ReglesDeLaRepresentationParParametres.RETRAIT_A_L_ECHEANCE, "false");
            assertThat(regles.retenue(ICI)).isEqualTo(new PolitiqueDeRepresentation(new SeuilDAge(16), 24, 60, false,
                    false));
        }
    }
}
