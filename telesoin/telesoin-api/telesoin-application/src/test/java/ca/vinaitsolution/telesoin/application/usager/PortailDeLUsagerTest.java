package ca.vinaitsolution.telesoin.application.usager;

import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.personnel;
import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.personnelDAilleurs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLePortailDeLUsager.VuePortail;
import ca.vinaitsolution.telesoin.application.usager.InviterAuPortail.CommandeProche;
import ca.vinaitsolution.telesoin.application.usager.InviterAuPortail.InvitationRemise;
import ca.vinaitsolution.telesoin.application.usager.LierUnProche.CommandeLiaison;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.consentement.FinaliteDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.usager.AucunTypeDeProcheAidant;
import ca.vinaitsolution.telesoin.domain.usager.CompteDUsagerDejaOuvert;
import ca.vinaitsolution.telesoin.domain.usager.CompteDeProcheIntrouvable;
import ca.vinaitsolution.telesoin.domain.usager.DureeDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.FinalitePortailAbsente;
import ca.vinaitsolution.telesoin.domain.usager.InvitationDejaActive;
import ca.vinaitsolution.telesoin.domain.usager.InvitationIntrouvable;
import ca.vinaitsolution.telesoin.domain.usager.InvitationNonActive;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.PortailNonConsenti;
import ca.vinaitsolution.telesoin.domain.usager.ProcheDejaLie;
import ca.vinaitsolution.telesoin.domain.usager.ProcheLieIntrouvable;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Portail de l'usager : invitation, révocation, proches liés (US-642, ADR-0244)")
class PortailDeLUsagerTest {

    private static final CommandeLiaison CONSULTATION = new CommandeLiaison("marc.boucher", true, false, true);

    private final PortailDeLUsagerDEssai banc = new PortailDeLUsagerDEssai();
    private final ContexteAutorisation infirmiere = personnel(Role.ROLE_TS_INTERVENANT);

    private InvitationRemise inviterRita() {
        banc.declarerLePortail(banc.rita, Nature.ACCORD);
        return banc.inviter.inviterLUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE);
    }

    private VuePortail portail() {
        return banc.consulter.consulter(infirmiere, banc.rita);
    }

    /** Un contexte aux permissions résolues : celles-ci seulement. */
    private static ContexteAutorisation avecSeulement(String... permissions) {
        return new ContexteAutorisation("inf.julie", ICI, Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT),
                Set.of(permissions));
    }

    private static Consentement accorde(IdentifiantUsager usager, String beneficiaire,
                                        ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur type) {
        return Consentement.accorder(usager, ICI, new Consentement.Beneficiaire(beneficiaire, type,
                PorteeConsentement.consultationSeule()), PortailDeLUsagerDEssai.DEBUT, "inf.julie");
    }

    @Nested
    @DisplayName("inviter l'usager")
    class InviterLUsager {

        @Test
        @DisplayName("sous la finalité « portail » accordée, l'invitation part : code et lien rendus une seule fois")
        void invitationEmise() {
            InvitationRemise remise = inviterRita();

            assertThat(remise.codeDeRemise()).matches("[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{8}");
            assertThat(remise.lienDActivation()).startsWith(InviterAuPortail.ADRESSE_D_ACTIVATION).hasSize(18 + 22);
            assertThat(remise.invitation().nature()).isEqualTo(NatureDInvitation.USAGER);
            assertThat(remise.invitation().etat()).isEqualTo(EtatDeLInvitation.ACTIVE);
            assertThat(remise.invitation().emisePar()).isEqualTo("inf.julie");
            assertThat(remise.invitation().echeance())
                    .isEqualTo(PortailDeLUsagerDEssai.DEBUT.plus(Duration.ofHours(72)));
            assertThat(remise.invitation().nomDuProche()).isNull();
            assertThat(remise.invitation().revoqueeA()).isNull();
            assertThat(banc.invitations.contenu).singleElement().satisfies(gardee -> {
                assertThat(gardee.secrets().code().hexadecimal()).doesNotContain(remise.codeDeRemise());
                assertThat(gardee.secrets().jeton().correspondA(remise.lienDActivation().substring(18))).isTrue();
            });
        }

        @Test
        @DisplayName("l'agente d'inscription invite aussi; pilotage, proche et administration ne le peuvent pas")
        void permission() {
            banc.declarerLePortail(banc.rita, Nature.ACCORD);
            assertThat(banc.inviter.inviterLUsager(personnel(Role.ROLE_TS_INSCRIPTION), banc.rita, CommandeDeRemise.EN_PERSONNE)).isNotNull();

            for (Role role : List.of(Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_PROCHE, Role.ROLE_TS_USAGER,
                    Role.ROLE_TS_ADMINISTRATION)) {
                assertThatThrownBy(() -> banc.inviter.inviterLUsager(personnel(role), banc.rita, CommandeDeRemise.EN_PERSONNE))
                        .as(role.name()).isInstanceOf(AccesRefuse.class);
            }
        }

        @Test
        @DisplayName("une fiche inconnue, ou d'un autre établissement, est introuvable")
        void ficheIntrouvable() {
            IdentifiantUsager ailleurs = banc.inscrire(PortailDeLUsagerDEssai.AILLEURS, "Gagnon", "Paul");

            assertThatThrownBy(() -> banc.inviter.inviterLUsager(infirmiere, new IdentifiantUsager(UUID.randomUUID()), CommandeDeRemise.EN_PERSONNE))
                    .isInstanceOf(RessourceIntrouvable.class).hasMessage("Usager introuvable.");
            assertThatThrownBy(() -> banc.inviter.inviterLUsager(infirmiere, ailleurs, CommandeDeRemise.EN_PERSONNE))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> banc.inviter.inviterLUsager(personnelDAilleurs(), banc.rita, CommandeDeRemise.EN_PERSONNE))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("sans accord consigné à la finalité « portail » — silence, refus, révocation —, rien ne part")
        void consentementExige() {
            assertThatThrownBy(() -> banc.inviter.inviterLUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE))
                    .isInstanceOf(PortailNonConsenti.class).hasMessageContaining("« Portail de l'usager »");
            banc.declarerLePortail(banc.rita, Nature.REFUS);
            assertThatThrownBy(() -> banc.inviter.inviterLUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE))
                    .isInstanceOf(PortailNonConsenti.class);
            banc.declarerLePortail(banc.rita, Nature.ACCORD);
            banc.declarerLePortail(banc.rita, Nature.REVOCATION);
            assertThatThrownBy(() -> banc.inviter.inviterLUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE))
                    .isInstanceOf(PortailNonConsenti.class);
            assertThat(banc.invitations.contenu).isEmpty();
        }

        @Test
        @DisplayName("sans finalité active qui encadre le portail, l'invitation est refusée, accord ou non")
        void finaliteAbsente() {
            banc.declarerLePortail(banc.rita, Nature.ACCORD);
            banc.referentiels.desactiver(ICI, FinaliteDeConsentement.REFERENTIEL,
                    banc.referentiels.valeur(ICI, FinaliteDeConsentement.REFERENTIEL, "PORTAIL"));

            assertThatThrownBy(() -> banc.inviter.inviterLUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE))
                    .isInstanceOf(FinalitePortailAbsente.class);
        }

        @Test
        @DisplayName("un usager qui a déjà un compte actif n'est pas réinvité; le compte d'un autre ne compte pas")
        void compteDejaOuvert() {
            banc.declarerLePortail(banc.rita, Nature.ACCORD);
            banc.ouvrirLeCompteDeLUsager(banc.inscrire(ICI, "Roy", "Jeanne"));
            assertThat(banc.inviter.inviterLUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE)).isNotNull();

            banc.ouvrirLeCompteDeLUsager(banc.rita);
            banc.invitations.contenu.clear();
            assertThatThrownBy(() -> banc.inviter.inviterLUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE))
                    .isInstanceOf(CompteDUsagerDejaOuvert.class);
        }

        @Test
        @DisplayName("une seule invitation active : la seconde attend la révocation ou l'échéance de la première")
        void uneSeuleActive() {
            InvitationRemise premiere = inviterRita();
            assertThatThrownBy(() -> banc.inviter.inviterLUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE))
                    .isInstanceOf(InvitationDejaActive.class);

            banc.revoquer.revoquer(infirmiere, banc.rita, UUID.fromString(premiere.invitation().identifiant()));
            InvitationRemise seconde = banc.inviter.inviterLUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE);
            banc.avancer(Duration.ofHours(72));

            assertThat(banc.inviter.inviterLUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE).codeDeRemise()).hasSize(8);
            assertThat(seconde.lienDActivation()).isNotEqualTo(premiere.lienDActivation());
        }

        @Test
        @DisplayName("l'échéance suit la durée que l'établissement retient")
        void dureeRetenue() {
            banc.duree.set(DureeDeLInvitation.enHeures(24));

            assertThat(inviterRita().invitation().echeance())
                    .isEqualTo(PortailDeLUsagerDEssai.DEBUT.plus(Duration.ofHours(24)));
        }
    }

    @Nested
    @DisplayName("inviter un nouveau proche")
    class InviterUnProche {

        @Test
        @DisplayName("l'invitation d'un proche porte son nom et sa portée, sans exiger le portail de l'usager")
        void invitationDUnProche() {
            InvitationRemise remise = banc.inviter.inviterUnProche(infirmiere, banc.rita,
                    new CommandeProche(" Hélène Côté ", true, true, false), CommandeDeRemise.EN_PERSONNE);

            assertThat(remise.invitation().nature()).isEqualTo(NatureDInvitation.PROCHE);
            assertThat(remise.invitation().nomDuProche()).isEqualTo("Hélène Côté");
            assertThat(banc.invitations.contenu).singleElement().satisfies(gardee ->
                    assertThat(gardee.proche()).hasValueSatisfying(proche -> {
                        assertThat(proche.portee()).isEqualTo(new PorteeConsentement(true, true, false));
                        assertThat(proche.type()).isEqualTo(TypesDeBeneficiaireDEssai.PROCHE_AIDANT);
                    }));
        }

        @Test
        @DisplayName("autant de proches que l'usager en désigne, sans plafond")
        void sansPlafond() {
            for (String nom : List.of("Marc", "Julie", "Hélène", "Louis")) {
                banc.inviter.inviterUnProche(infirmiere, banc.rita, new CommandeProche(nom, true, false, false), CommandeDeRemise.EN_PERSONNE);
            }

            assertThat(portail().invitationsDeProches()).hasSize(4)
                    .allSatisfy(vue -> assertThat(vue.etat()).isEqualTo(EtatDeLInvitation.ACTIVE));
        }

        @Test
        @DisplayName("inviter un proche promet un consentement : la permission des consentements s'y ajoute")
        void permissionDesConsentements() {
            CommandeProche commande = new CommandeProche("Marc", true, false, false);

            assertThatThrownBy(() -> banc.inviter.inviterUnProche(avecSeulement(AccesAuPortail.INVITER), banc.rita,
                    commande, CommandeDeRemise.EN_PERSONNE)).isInstanceOf(AccesRefuse.class);
            assertThat(banc.inviter.inviterUnProche(avecSeulement(AccesAuPortail.INVITER,
                    AccesAuPortail.GERER_LES_CONSENTEMENTS), banc.rita, commande, CommandeDeRemise.EN_PERSONNE)).isNotNull();
        }

        @Test
        @DisplayName("un nom vide, une portée vide ou aucun type de proche aidant sont refusés")
        void saisieRefusee() {
            assertThatThrownBy(() -> banc.inviter.inviterUnProche(infirmiere, banc.rita,
                    new CommandeProche(" ", true, false, false), CommandeDeRemise.EN_PERSONNE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> banc.inviter.inviterUnProche(infirmiere, banc.rita,
                    new CommandeProche("Marc", false, false, false), CommandeDeRemise.EN_PERSONNE)).isInstanceOf(RegleMetierViolee.class);
            banc.referentiels.desactiver(ICI, Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE,
                    TypesDeBeneficiaireDEssai.PROCHE_AIDANT.valeur());
            assertThatThrownBy(() -> banc.inviter.inviterUnProche(infirmiere, banc.rita,
                    new CommandeProche("Marc", true, false, false), CommandeDeRemise.EN_PERSONNE)).isInstanceOf(AucunTypeDeProcheAidant.class);
        }
    }

    @Nested
    @DisplayName("révoquer")
    class Revoquer {

        @Test
        @DisplayName("révoquée, l'invitation se lit comme telle et ne se révoque pas deux fois")
        void revoquer() {
            UUID invitation = UUID.fromString(inviterRita().invitation().identifiant());
            banc.revoquer.revoquer(infirmiere, banc.rita, invitation);

            assertThat(portail().invitationDeLUsager().etat()).isEqualTo(EtatDeLInvitation.REVOQUEE);
            assertThat(portail().invitationDeLUsager().revoqueeA()).isEqualTo(PortailDeLUsagerDEssai.DEBUT);
            assertThatThrownBy(() -> banc.revoquer.revoquer(infirmiere, banc.rita, invitation))
                    .isInstanceOf(InvitationNonActive.class);
        }

        @Test
        @DisplayName("une invitation inconnue, d'une autre fiche ou d'un autre établissement est introuvable")
        void introuvable() {
            UUID invitation = UUID.fromString(inviterRita().invitation().identifiant());
            IdentifiantUsager autre = banc.inscrire(ICI, "Roy", "Jeanne");

            assertThatThrownBy(() -> banc.revoquer.revoquer(infirmiere, banc.rita, UUID.randomUUID()))
                    .isInstanceOf(InvitationIntrouvable.class);
            assertThatThrownBy(() -> banc.revoquer.revoquer(infirmiere, autre, invitation))
                    .isInstanceOf(InvitationIntrouvable.class);
            assertThatThrownBy(() -> banc.revoquer.revoquer(personnelDAilleurs(), banc.rita, invitation))
                    .isInstanceOf(InvitationIntrouvable.class);
            assertThatThrownBy(() -> banc.revoquer.revoquer(personnel(Role.ROLE_TS_PILOTAGE), banc.rita, invitation))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(portail().invitationDeLUsager().etat()).isEqualTo(EtatDeLInvitation.ACTIVE);
        }
    }

    @Nested
    @DisplayName("consulter")
    class Consulter {

        @Test
        @DisplayName("une fiche jamais invitée n'a ni invitation ni proche lié")
        void vide() {
            VuePortail vue = portail();

            assertThat(vue.invitationDeLUsager()).isNull();
            assertThat(vue.invitationsDeProches()).isEmpty();
            assertThat(vue.prochesLies()).isEmpty();
        }

        @Test
        @DisplayName("la dernière invitation de l'usager, celles des proches, et l'échéance lue à l'heure qu'il est")
        void derniereEtEcheance() {
            UUID premiere = UUID.fromString(inviterRita().invitation().identifiant());
            banc.revoquer.revoquer(infirmiere, banc.rita, premiere);
            banc.avancer(Duration.ofMinutes(5));
            String seconde = banc.inviter.inviterLUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE).invitation().identifiant();
            banc.inviter.inviterUnProche(infirmiere, banc.rita, new CommandeProche("Hélène", true, false, false), CommandeDeRemise.EN_PERSONNE);

            assertThat(portail().invitationDeLUsager().identifiant()).isEqualTo(seconde);
            assertThat(portail().invitationsDeProches()).extracting(VueInvitation::nomDuProche)
                    .containsExactly("Hélène");
            banc.avancer(Duration.ofDays(3));
            assertThat(portail().invitationDeLUsager().etat()).isEqualTo(EtatDeLInvitation.ECHUE);
        }

        @Test
        @DisplayName("lecture refusée sans la permission, fiche inconnue introuvable")
        void refus() {
            assertThatThrownBy(() -> banc.consulter.consulter(personnel(Role.ROLE_TS_PROCHE), banc.rita))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> banc.consulter.consulter(infirmiere, new IdentifiantUsager(UUID.randomUUID())))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("seuls les proches aidants liés et actifs y figurent, nommés par leur compte")
        void prochesLies() {
            banc.lier.lier(infirmiere, banc.rita, CONSULTATION);
            banc.consentements.enregistrer(accorde(banc.rita, "rpa.lavoie",
                    TypesDeBeneficiaireDEssai.PERSONNEL_MILIEU_VIE));
            banc.consentements.enregistrer(accorde(banc.rita, "voisine.sans.compte",
                    TypesDeBeneficiaireDEssai.PROCHE_AIDANT));

            assertThat(portail().prochesLies()).extracting(ConsulterLePortailDeLUsager.VueProcheLie::nom)
                    .containsExactlyInAnyOrder("Marc Boucher", "voisine.sans.compte");
            assertThat(portail().prochesLies()).filteredOn(vue -> "Marc Boucher".equals(vue.nom())).singleElement()
                    .satisfies(vue -> {
                        assertThat(vue.identifiant()).isEqualTo("marc.boucher");
                        assertThat(vue.consultation()).isTrue();
                        assertThat(vue.saisie()).isFalse();
                        assertThat(vue.notifications()).isTrue();
                        assertThat(vue.accordeA()).isEqualTo(PortailDeLUsagerDEssai.DEBUT);
                    });
        }
    }

    @Nested
    @DisplayName("lier et délier un proche")
    class Lier {

        @Test
        @DisplayName("la liaison est le consentement de l'usager, au bénéfice du compte du proche")
        void lier() {
            UUID consentement = banc.lier.lier(infirmiere, banc.rita, CONSULTATION);

            assertThat(banc.consentements.contenu).singleElement().satisfies(lie -> {
                assertThat(lie.identifiant()).isEqualTo(consentement);
                assertThat(lie.beneficiaire()).isEqualTo("marc.boucher");
                assertThat(lie.typeBeneficiaire()).isEqualTo(TypesDeBeneficiaireDEssai.PROCHE_AIDANT);
                assertThat(lie.portee()).isEqualTo(new PorteeConsentement(true, false, true));
                assertThat(lie.recueilliPar()).isEqualTo("inf.julie");
            });
        }

        @Test
        @DisplayName("des parents séparés ont chacun leur liaison; un même proche n'est pas lié deux fois")
        void parentsSepares() {
            banc.lier.lier(infirmiere, banc.rita, CONSULTATION);
            banc.lier.lier(infirmiere, banc.rita, new CommandeLiaison("julie.boucher", true, true, true));

            assertThat(portail().prochesLies()).hasSize(2);
            assertThatThrownBy(() -> banc.lier.lier(infirmiere, banc.rita, CONSULTATION))
                    .isInstanceOf(ProcheDejaLie.class);
        }

        @Test
        @DisplayName("seul un compte actif de proche aidant de l'établissement se lie")
        void compteDeProcheExige() {
            banc.ouvrirUnCompte("inf.roy", "Inf. Roy", Role.ROLE_TS_INTERVENANT, true);
            banc.ouvrirUnCompte("ancien.proche", "Ancien Proche", Role.ROLE_TS_PROCHE, false);

            for (String identifiant : List.of("inconnu", "inf.roy", "ancien.proche")) {
                assertThatThrownBy(() -> banc.lier.lier(infirmiere, banc.rita,
                        new CommandeLiaison(identifiant, true, false, false)))
                        .as(identifiant).isInstanceOf(CompteDeProcheIntrouvable.class);
            }
            assertThatThrownBy(() -> banc.lier.lier(infirmiere, banc.rita,
                    new CommandeLiaison("marc.boucher", false, false, false))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> banc.lier.lier(avecSeulement(AccesAuPortail.INVITER), banc.rita, CONSULTATION))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> banc.lier.lier(infirmiere, new IdentifiantUsager(UUID.randomUUID()),
                    CONSULTATION)).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("délier révoque le consentement aussitôt; le proche peut être lié de nouveau ensuite")
        void delier() {
            UUID consentement = banc.lier.lier(infirmiere, banc.rita, CONSULTATION);
            banc.lier.delier(infirmiere, banc.rita, consentement);

            assertThat(banc.consentements.contenu).singleElement()
                    .satisfies(lie -> assertThat(lie.estActifA(PortailDeLUsagerDEssai.DEBUT)).isFalse());
            assertThat(portail().prochesLies()).isEmpty();
            assertThatThrownBy(() -> banc.lier.delier(infirmiere, banc.rita, consentement))
                    .isInstanceOf(ProcheLieIntrouvable.class);
            assertThat(banc.lier.lier(infirmiere, banc.rita, CONSULTATION)).isNotEqualTo(consentement);
        }

        @Test
        @DisplayName("un consentement inconnu, d'une autre fiche ou d'un milieu de vie ne se délie pas d'ici")
        void delierIntrouvable() {
            UUID marc = banc.lier.lier(infirmiere, banc.rita, CONSULTATION);
            Consentement rpa = accorde(banc.rita, "rpa.lavoie", TypesDeBeneficiaireDEssai.PERSONNEL_MILIEU_VIE);
            banc.consentements.enregistrer(rpa);
            IdentifiantUsager autre = banc.inscrire(ICI, "Roy", "Jeanne");

            for (UUID vise : List.of(UUID.randomUUID(), rpa.identifiant())) {
                assertThatThrownBy(() -> banc.lier.delier(infirmiere, banc.rita, vise))
                        .isInstanceOf(ProcheLieIntrouvable.class);
            }
            assertThatThrownBy(() -> banc.lier.delier(infirmiere, autre, marc))
                    .isInstanceOf(ProcheLieIntrouvable.class);
            assertThatThrownBy(() -> banc.lier.delier(personnelDAilleurs(), banc.rita, marc))
                    .isInstanceOf(ProcheLieIntrouvable.class);
            assertThatThrownBy(() -> banc.lier.delier(personnel(Role.ROLE_TS_PROCHE), banc.rita, marc))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("paramètre de l'établissement")
    class Parametre {

        private final ParametresDEssai depot = new ParametresDEssai(Clock.fixed(PortailDeLUsagerDEssai.DEBUT,
                ZoneOffset.UTC));
        private final DureeDesInvitationsParParametre durees = new DureeDesInvitationsParParametre(
                new ParametresDEtablissement(CatalogueDesModules.constituer(List.of(DescripteurDeModule.declarer(
                        DureeDesInvitationsParParametre.MODULE, "1", Set.of(), Set.of("usager"), false)
                        .avecParametres(DureeDesInvitationsParParametre.champ()))), depot,
                        Clock.fixed(PortailDeLUsagerDEssai.DEBUT, ZoneOffset.UTC)));

        @Test
        @DisplayName("72 heures par défaut, la valeur fixée par l'établissement sinon")
        void duree() {
            assertThat(durees.retenue(ICI)).isEqualTo(DureeDeLInvitation.parDefaut());
            assertThat(DureeDesInvitationsParParametre.champ().defaut()).isEqualTo("72");

            depot.avec(ICI, DureeDesInvitationsParParametre.MODULE, DureeDesInvitationsParParametre.PARAMETRE, "24");

            assertThat(durees.retenue(ICI)).isEqualTo(DureeDeLInvitation.enHeures(24));
        }
    }
}
