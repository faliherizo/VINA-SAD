package ca.vinaitsolution.telesoin.application.usager;

import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.ORIGINE;
import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.personnel;
import static ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise.COURRIEL;
import static ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise.EN_PERSONNE;
import static ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise.LETTRE;
import static ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise.TEXTO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.MessagerieDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.usager.InviterAuPortail.CommandeProche;
import ca.vinaitsolution.telesoin.application.usager.InviterAuPortail.InvitationRemise;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemiseIndisponible;
import ca.vinaitsolution.telesoin.domain.usager.CoordonneeDeRemiseAbsente;
import ca.vinaitsolution.telesoin.domain.usager.CoordonneesDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessageDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.PartDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.RemiseDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.RemiseNonAboutie;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Remise de l'invitation au portail par ses canaux (US-644, ADR-0244)")
class RemiseDeLInvitationAuPortailTest {

    private static final String COURRIEL_DE_RITA = "rita.tremblay@exemple.invalid";
    private static final String TELEPHONE_DE_RITA = "418 555-0142";

    private final PortailDeLUsagerDEssai banc = new PortailDeLUsagerDEssai();
    private final ContexteAutorisation infirmiere = personnel(Role.ROLE_TS_INTERVENANT);

    private static CommandeDeRemise remise(CanalDeRemise lien, CanalDeRemise code) {
        return new CommandeDeRemise(new RemiseDeLInvitation(lien, code), LangueDeLInvitation.FRANCAIS);
    }

    private IdentifiantUsager fiche(String telephone, String courriel) {
        IdentifiantUsager usager = banc.inscrireAvecCoordonnees(telephone, courriel);
        banc.declarerLePortail(usager, Nature.ACCORD);
        return usager;
    }

    private InvitationRemise inviter(IdentifiantUsager usager, CommandeDeRemise remise) {
        return banc.inviter.inviterLUsager(infirmiere, usager, remise);
    }

    @Nested
    @DisplayName("à distance, aux coordonnées de la fiche")
    class ADistance {

        @Test
        @DisplayName("lien par courriel, code en personne : le courriel ne porte que le lien complet; l'écran, le code")
        void courrielEtPersonne() {
            IdentifiantUsager rita = fiche(null, COURRIEL_DE_RITA);

            InvitationRemise remise = inviter(rita, remise(COURRIEL, EN_PERSONNE));

            assertThat(remise.codeDeRemise()).hasSize(8);
            assertThat(remise.lienDActivation()).isNull();
            assertThat(banc.courriels.remis).singleElement().satisfies(message -> {
                assertThat(message.destinataire()).isEqualTo(COURRIEL_DE_RITA);
                assertThat(message.part()).isEqualTo(PartDeLInvitation.LIEN);
                assertThat(message.valeur()).startsWith(ORIGINE + "/activation#jeton=")
                        .doesNotContain(remise.codeDeRemise());
                assertThat(message.expediteur()).isEmpty();
                assertThat(banc.invitations.contenu).singleElement().satisfies(gardee -> assertThat(
                        gardee.secrets().jeton().correspondA(message.valeur().substring(ORIGINE.length() + 18)))
                        .isTrue());
            });
            assertThat(banc.textos.remis).isEmpty();
            assertThat(remise.precisionAuJournal()).isEqualTo("remise : lien COURRIEL, code EN_PERSONNE");
        }

        @Test
        @DisplayName("lien par courriel, code par texto : deux messages, le code d'abord; rien n'est montré à l'écran")
        void courrielEtTexto() {
            IdentifiantUsager rita = fiche(TELEPHONE_DE_RITA, COURRIEL_DE_RITA);

            InvitationRemise remise = inviter(rita, remise(COURRIEL, TEXTO));

            assertThat(remise.codeDeRemise()).isNull();
            assertThat(remise.lienDActivation()).isNull();
            MessageDInvitation texto = banc.textos.remis.getFirst();
            assertThat(texto.destinataire()).isEqualTo(TELEPHONE_DE_RITA);
            assertThat(texto.part()).isEqualTo(PartDeLInvitation.CODE);
            assertThat(texto.valeur()).matches("[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{8}");
            assertThat(banc.courriels.remis.getFirst().valeur()).doesNotContain(texto.valeur());
        }

        @Test
        @DisplayName("lien par texto, code par lettre, en anglais, sous l'adresse d'expédition de l'établissement")
        void textoEtLettre() {
            banc.expediteur.set("portail@cisss.exemple.invalid");
            IdentifiantUsager rita = fiche(TELEPHONE_DE_RITA, null);

            InvitationRemise remise = inviter(rita, new CommandeDeRemise(new RemiseDeLInvitation(TEXTO, LETTRE),
                    LangueDeLInvitation.ANGLAIS));

            assertThat(remise.codeDeRemise()).hasSize(8);
            assertThat(remise.lienDActivation()).isNull();
            assertThat(banc.textos.remis).singleElement().satisfies(message -> {
                assertThat(message.part()).isEqualTo(PartDeLInvitation.LIEN);
                assertThat(message.langue()).isEqualTo(LangueDeLInvitation.ANGLAIS);
                assertThat(message.expediteur()).contains("portail@cisss.exemple.invalid");
            });
        }
    }

    @Nested
    @DisplayName("en main propre")
    class EnMainPropre {

        @Test
        @DisplayName("par lettre ou à l'écran, rien ne part : le code et le lien relatif sont rendus une fois")
        void rienNePart() {
            for (CanalDeRemise canal : List.of(LETTRE, EN_PERSONNE)) {
                PortailDeLUsagerDEssai autre = new PortailDeLUsagerDEssai();
                autre.declarerLePortail(autre.rita, Nature.ACCORD);

                InvitationRemise remise = autre.inviter.inviterLUsager(infirmiere, autre.rita,
                        new CommandeDeRemise(RemiseDeLInvitation.enMainPropre(canal), LangueDeLInvitation.FRANCAIS));

                assertThat(remise.codeDeRemise()).hasSize(8);
                assertThat(remise.lienDActivation()).startsWith(InviterAuPortail.ADRESSE_D_ACTIVATION);
                assertThat(remise.remise().lien()).isEqualTo(canal);
                assertThat(autre.courriels.remis).isEmpty();
                assertThat(autre.textos.remis).isEmpty();
            }
        }

        @Test
        @DisplayName("un proche reçoit la sienne en main propre; à distance, il est refusé sans rien émettre")
        void proche() {
            CommandeProche helene = new CommandeProche("Hélène Côté", true, false, false);

            assertThatThrownBy(() -> banc.inviter.inviterUnProche(infirmiere, banc.rita, helene,
                    remise(COURRIEL, EN_PERSONNE))).isInstanceOf(CoordonneeDeRemiseAbsente.class);
            assertThat(banc.invitations.contenu).isEmpty();

            InvitationRemise remise = banc.inviter.inviterUnProche(infirmiere, banc.rita, helene,
                    new CommandeDeRemise(RemiseDeLInvitation.enMainPropre(LETTRE), LangueDeLInvitation.FRANCAIS));
            assertThat(remise.codeDeRemise()).hasSize(8);
            assertThat(remise.precisionAuJournal()).isEqualTo("remise : lien LETTRE, code LETTRE");
        }
    }

    @Nested
    @DisplayName("refus avant toute émission")
    class Refus {

        @Test
        @DisplayName("la fiche sans courriel ou sans téléphone refuse le canal qui en aurait besoin")
        void coordonneeAbsente() {
            IdentifiantUsager rita = fiche(null, null);

            assertThatThrownBy(() -> inviter(rita, remise(COURRIEL, EN_PERSONNE)))
                    .isInstanceOf(CoordonneeDeRemiseAbsente.class);
            assertThatThrownBy(() -> inviter(rita, remise(TEXTO, LETTRE)))
                    .isInstanceOf(CoordonneeDeRemiseAbsente.class);
            assertThat(banc.invitations.contenu).isEmpty();
        }

        @Test
        @DisplayName("un canal sans fournisseur est refusé, et rien n'est émis")
        void indisponible() {
            banc.textos.disponible.set(false);
            IdentifiantUsager rita = fiche(TELEPHONE_DE_RITA, COURRIEL_DE_RITA);

            assertThatThrownBy(() -> inviter(rita, remise(COURRIEL, TEXTO)))
                    .isInstanceOf(CanalDeRemiseIndisponible.class);
            assertThatThrownBy(() -> inviter(rita, remise(TEXTO, LETTRE)))
                    .isInstanceOf(CanalDeRemiseIndisponible.class);
            assertThat(banc.courriels.remis).isEmpty();
            assertThat(banc.invitations.contenu).isEmpty();
        }

        @Test
        @DisplayName("un transport en panne ne laisse aucune invitation active : la suivante peut partir")
        void panne() {
            IdentifiantUsager rita = fiche(null, COURRIEL_DE_RITA);
            banc.courriels.enPanne.set(true);

            assertThatThrownBy(() -> inviter(rita, remise(COURRIEL, EN_PERSONNE)))
                    .isInstanceOf(RemiseNonAboutie.class);
            assertThat(banc.invitations.contenu).isEmpty();

            banc.courriels.enPanne.set(false);
            assertThat(inviter(rita, remise(COURRIEL, LETTRE)).codeDeRemise()).hasSize(8);
        }
    }

    @Nested
    @DisplayName("la remise, hors du cas d'utilisation")
    class Remettre {

        private final MessagerieDEssai courriels = new MessagerieDEssai(COURRIEL);
        private final CoordonneesDeRemise coordonnees = new CoordonneesDeRemise(
                ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation.USAGER, Optional.of(COURRIEL_DE_RITA),
                Optional.of(TELEPHONE_DE_RITA));

        @Test
        @DisplayName("sans origine publique, le lien ne part pas à distance; l'écran et la lettre restent offerts")
        void sansOrigine() {
            RemettreLInvitation remettre = new RemettreLInvitation(List.of(courriels), new AdresseDActivation(" "),
                    etablissement -> Optional.empty());

            assertThatThrownBy(() -> remettre.exigerPossible(new RemiseDeLInvitation(COURRIEL, LETTRE), coordonnees))
                    .isInstanceOf(CanalDeRemiseIndisponible.class);
            remettre.exigerPossible(RemiseDeLInvitation.enMainPropre(LETTRE), coordonnees);
        }

        @Test
        @DisplayName("un canal qu'aucune messagerie ne sert est indisponible")
        void sansMessagerie() {
            RemettreLInvitation remettre = new RemettreLInvitation(List.of(courriels), new AdresseDActivation(ORIGINE),
                    etablissement -> Optional.empty());

            assertThatThrownBy(() -> remettre.exigerPossible(new RemiseDeLInvitation(COURRIEL, TEXTO), coordonnees))
                    .isInstanceOf(CanalDeRemiseIndisponible.class);
        }

        @Test
        @DisplayName("l'origine publique se complète sans barre oblique en double")
        void adresse() {
            assertThat(new AdresseDActivation(" https://telesoin.exemple/ ").complete("J3T0N"))
                    .isEqualTo("https://telesoin.exemple/activation#jeton=J3T0N");
            assertThat(new AdresseDActivation(null).estConfiguree()).isFalse();
            assertThatThrownBy(() -> new AdresseDActivation("").complete("J3T0N"))
                    .isInstanceOf(IllegalStateException.class);
            assertThat(AdresseDActivation.relative("J3T0N")).isEqualTo("/activation#jeton=J3T0N");
        }

        @Test
        @DisplayName("la commande par défaut remet tout à l'écran, en français")
        void parDefaut() {
            assertThat(CommandeDeRemise.EN_PERSONNE.remise()).isEqualTo(RemiseDeLInvitation.enMainPropre(EN_PERSONNE));
            assertThat(CommandeDeRemise.EN_PERSONNE.langue()).isEqualTo(LangueDeLInvitation.FRANCAIS);
            assertThatThrownBy(() -> new CommandeDeRemise(null, LangueDeLInvitation.FRANCAIS))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new CommandeDeRemise(CommandeDeRemise.EN_PERSONNE.remise(), null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("l'adresse d'expédition de l'établissement (DYN-05)")
    class Expediteur {

        private final ParametresDEssai depot = new ParametresDEssai(Clock.fixed(PortailDeLUsagerDEssai.DEBUT,
                ZoneOffset.UTC));
        private final ExpediteurDesInvitationsParParametre expediteur = new ExpediteurDesInvitationsParParametre(
                new ParametresDEtablissement(CatalogueDesModules.constituer(List.of(DescripteurDeModule.declarer(
                        DureeDesInvitationsParParametre.MODULE, "1", Set.of(), Set.of("usager"), false)
                        .avecParametres(ExpediteurDesInvitationsParParametre.champ()))), depot,
                        Clock.fixed(PortailDeLUsagerDEssai.DEBUT, ZoneOffset.UTC)));

        @Test
        @DisplayName("absente par défaut ou laissée vide; celle de l'établissement sinon")
        void expediteur() {
            assertThat(expediteur.de(ICI)).isEmpty();
            assertThat(ExpediteurDesInvitationsParParametre.champ().cle())
                    .isEqualTo(ExpediteurDesInvitationsParParametre.PARAMETRE);

            depot.avec(ICI, DureeDesInvitationsParParametre.MODULE, ExpediteurDesInvitationsParParametre.PARAMETRE,
                    "   ");
            assertThat(expediteur.de(ICI)).isEmpty();

            depot.avec(ICI, DureeDesInvitationsParParametre.MODULE, ExpediteurDesInvitationsParParametre.PARAMETRE,
                    " portail@cisss.exemple.invalid ");
            assertThat(expediteur.de(ICI)).contains("portail@cisss.exemple.invalid");
        }
    }
}
