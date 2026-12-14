package ca.vinaitsolution.telesoin.application.usager;

import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.personnel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.EchelleDeGarantie;
import ca.vinaitsolution.telesoin.domain.identite.FederationCitoyenne;
import ca.vinaitsolution.telesoin.domain.identite.GarantieDIdentiteInsuffisante;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteAttestee;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteNumeriqueDejaLiee;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteNumeriqueNonOfferte;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.identite.SujetInstitutionnel;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.ActivationRefusee;
import ca.vinaitsolution.telesoin.domain.usager.DureeDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.EmpreinteDeSecret;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.InvitationEmise;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import java.net.URI;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Activation du compte du portail avec l'identité numérique citoyenne (US-649, ADR-0264)")
class ActiverParIdentiteNumeriqueTest {

    private static final LocalDate NAISSANCE = LocalDate.of(1948, 5, 31);
    private static final String EMETTEUR = "https://id.exemple/realms/citoyen";

    private final PortailDeLUsagerDEssai banc = new PortailDeLUsagerDEssai();
    private final ContexteAutorisation infirmiere = personnel(Role.ROLE_TS_INTERVENANT);

    private record Recue(String jeton, String code) {
    }

    private static FederationCitoyenne federation(String hote, boolean active) {
        return FederationCitoyenne.declarer(new FederationCitoyenne.Declaration(ICI, "Identité numérique (simulée)",
                        URI.create("https://" + hote + "/realms/citoyen"), "telesoin",
                        new ReferenceDeSecret("env:OIDC_CITOYEN"), List.of(), null, active),
                new EchelleDeGarantie(List.of("loa1", "loa2", "loa3")), "loa2", "exploitant", PortailDeLUsagerDEssai.DEBUT);
    }

    @BeforeEach
    void offrir() {
        banc.identiteNumerique.enregistrer(federation("id.exemple", true));
    }

    private Recue inviterRita() {
        banc.declarerLePortail(banc.rita, Nature.ACCORD);
        return recue(banc.inviter.inviterLUsager(infirmiere, banc.rita, CommandeDeRemise.EN_PERSONNE));
    }

    private Recue inviterHelene() {
        return recue(banc.inviter.inviterUnProche(infirmiere, banc.rita,
                new InviterAuPortail.CommandeProche("Hélène Côté", true, false, true), CommandeDeRemise.EN_PERSONNE));
    }

    private static Recue recue(InviterAuPortail.InvitationRemise remise) {
        return new Recue(remise.lienDActivation().substring(InviterAuPortail.ADRESSE_D_ACTIVATION.length()),
                remise.codeDeRemise());
    }

    private ActiverParIdentiteNumerique.Depart commencer(Recue recue) {
        return banc.activerParIdentiteNumerique.commencer(new ActiverParIdentiteNumerique.Preuve(recue.jeton(),
                recue.code(), NAISSANCE));
    }

    private void attester(String code, String sujet, String garantie) {
        banc.identiteNumerique.attestations.put(code, new IdentiteAttestee(sujet,
                new SujetInstitutionnel(EMETTEUR, sujet), banc.maintenant.get(), false, null, garantie));
    }

    private ActiverParIdentiteNumerique.CompteLie achever(ActiverParIdentiteNumerique.Depart depart, String code) {
        return banc.activerParIdentiteNumerique.achever(code, depart.enCours().demande().etat(), depart.enCours());
    }

    private InvitationAuPortailDeLUsager premiere() {
        return banc.invitations.contenu.get(0);
    }

    private CompteUtilisateur compte(String identifiant) {
        return banc.comptes.parIdentifiantDeConnexion(identifiant).orElseThrow();
    }

    @Nested
    @DisplayName("premier temps : la preuve de l'invitation, puis le départ chez le fournisseur citoyen")
    class Depart {

        @Test
        @DisplayName("preuve juste : adresse du fournisseur de l'établissement, rien de consommé, aucun jeton retenu")
        void depart() {
            Recue recue = inviterRita();

            ActiverParIdentiteNumerique.Depart depart = commencer(recue);

            assertThat(depart.adresse()).startsWith("https://id.exemple/realms/citoyen/autoriser?state=");
            assertThat(depart.enCours().jeton()).isEqualTo(EmpreinteDeSecret.de(recue.jeton()));
            assertThat(depart.enCours().demande().etablissement()).isEqualTo(ICI);
            assertThat(depart.enCours().demande().invite()).isEqualTo(DemandeDeFederation.Invite.CONNEXION);
            assertThat(premiere().etatA(banc.maintenant.get())).isEqualTo(EtatDeLInvitation.ACTIVE);
            assertThat(premiere().activation().echecs()).isZero();
        }

        @Test
        @DisplayName("preuve fausse ou jeton inconnu : même refus que l'activation par mot de passe, l'essai compte")
        void preuveFausse() {
            Recue recue = inviterRita();
            assertThatThrownBy(() -> commencer(new Recue(recue.jeton(), "AAAAAAAA")))
                    .isInstanceOf(ActivationRefusee.class);
            assertThatThrownBy(() -> commencer(new Recue(null, recue.code()))).isInstanceOf(ActivationRefusee.class);
            assertThat(premiere().activation().echecs()).isEqualTo(1);
            assertThat(banc.authentifications).anyMatch(ligne -> ligne.startsWith("inconnu ")
                    && ligne.endsWith(ActiverParIdentiteNumerique.VOIE));
        }

        @Test
        @DisplayName("établissement sans identité numérique, ou désactivée : non offerte, l'invitation reste active")
        void nonOfferte() {
            Recue recue = inviterRita();
            banc.identiteNumerique.enregistrer(federation("id.exemple", false));
            assertThatThrownBy(() -> commencer(recue)).isInstanceOf(IdentiteNumeriqueNonOfferte.class);
            assertThat(premiere().etatA(banc.maintenant.get())).isEqualTo(EtatDeLInvitation.ACTIVE);
        }

        @Test
        @DisplayName("fournisseur injoignable : dit, et consigné")
        void injoignable() {
            Recue recue = inviterRita();
            banc.identiteNumerique.enregistrer(federation("panne.exemple", true));
            assertThatThrownBy(() -> commencer(recue)).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("injoignable");
            assertThat(banc.authentifications).anyMatch(ligne -> ligne.contains("FOURNISSEUR_INJOIGNABLE"));
        }

        @Test
        @DisplayName("la preuve saisie ne se montre pas")
        void masquee() {
            assertThat(new ActiverParIdentiteNumerique.Preuve("jeton", "CODE", NAISSANCE).toString())
                    .doesNotContain("jeton").doesNotContain("CODE");
        }
    }

    @Nested
    @DisplayName("second temps : au retour, la liaison iss + sub et le compte, en un seul tout")
    class Retour {

        @Test
        @DisplayName("l'usager : compte ouvert, invitation consommée, identité liée, mot de passe que nul ne connaît")
        void usager() {
            ActiverParIdentiteNumerique.Depart depart = commencer(inviterRita());
            attester("bon", "sub-rita", "loa3");

            ActiverParIdentiteNumerique.CompteLie lie = achever(depart, "bon");

            assertThat(lie.nature()).isEqualTo(NatureDInvitation.USAGER);
            assertThat(lie.etablissement()).isEqualTo(ICI);
            CompteUtilisateur compte = compte(lie.identifiant());
            assertThat(compte.roles()).containsExactly(Role.ROLE_TS_USAGER);
            assertThat(compte.identifiantMetier()).isEqualTo(banc.rita.toString());
            assertThat(compte.nomAffichage()).isEqualTo("Rita Tremblay");
            assertThat(compte.empreinteMotDePasse()).startsWith("empreinte:").hasSize("empreinte:".length() + 64);
            assertThat(premiere().etatA(banc.maintenant.get())).isEqualTo(EtatDeLInvitation.CONSOMMEE);
            assertThat(banc.identiteNumerique.liaisons()).singleElement().satisfies(liaison -> {
                assertThat(liaison.compte()).isEqualTo(lie.identifiant());
                assertThat(liaison.sujet()).isEqualTo(new SujetInstitutionnel(EMETTEUR, "sub-rita"));
                assertThat(liaison.lieeA()).isEqualTo(banc.maintenant.get());
            });
            assertThat(banc.authentifications).contains("réussite " + lie.identifiant() + " : "
                    + ActiverParIdentiteNumerique.VOIE);
        }

        @Test
        @DisplayName("le proche : son compte, au nom de l'invitation; le second facteur imposé est retenu")
        void proche() {
            banc.secondFacteurImpose.set(true);
            ActiverParIdentiteNumerique.Depart depart = commencer(inviterHelene());
            attester("bon", "sub-helene", "loa2");

            ActiverParIdentiteNumerique.CompteLie lie = achever(depart, "bon");

            assertThat(lie.nature()).isEqualTo(NatureDInvitation.PROCHE);
            assertThat(compte(lie.identifiant()).roles()).containsExactly(Role.ROLE_TS_PROCHE);
            assertThat(compte(lie.identifiant()).nomAffichage()).isEqualTo("Hélène Côté");
            assertThat(premiere().activation().secondFacteurImpose()).isTrue();
        }

        @Test
        @DisplayName("invitation réémise d'un usager qui a son compte : repris tel quel, et lié")
        void compteRepris() {
            Recue recue = inviterRita();
            banc.ouvrirLeCompteDeLUsager(banc.rita);
            ActiverParIdentiteNumerique.Depart depart = commencer(recue);
            attester("bon", "sub-rita", "loa2");

            ActiverParIdentiteNumerique.CompteLie lie = achever(depart, "bon");

            assertThat(lie.identifiant()).isEqualTo("u7kq-3mpx-9w");
            assertThat(compte("u7kq-3mpx-9w").empreinteMotDePasse()).as("le mot de passe reste").isEqualTo("empreinte");
            assertThat(premiere().activation().compteOuvert()).isEqualTo("u7kq-3mpx-9w");
            assertThat(banc.identiteNumerique.duCompte(ICI, EMETTEUR, "u7kq-3mpx-9w")).isPresent();
        }

        @Test
        @DisplayName("compte repris suspendu : refusé comme les autres, l'invitation reste active")
        void compteSuspendu() {
            Recue recue = inviterRita();
            banc.ouvrirLeCompteDeLUsager(banc.rita);
            CompteUtilisateur suspendu = compte("u7kq-3mpx-9w");
            suspendu.desactiver();
            banc.comptes.enregistrer(suspendu);
            ActiverParIdentiteNumerique.Depart depart = commencer(recue);
            attester("bon", "sub-rita", "loa2");

            assertThatThrownBy(() -> achever(depart, "bon")).isInstanceOf(ActivationRefusee.class);
            assertThat(premiere().etatA(banc.maintenant.get())).isEqualTo(EtatDeLInvitation.ACTIVE);
            assertThat(banc.identiteNumerique.liaisons()).isEmpty();
        }

        @Test
        @DisplayName("compte repris déjà lié à une autre identité : refusé, une identité par compte")
        void compteDejaLie() {
            Recue recue = inviterRita();
            banc.ouvrirLeCompteDeLUsager(banc.rita);
            banc.identiteNumerique.lier(new LiaisonALIdentiteNumerique(ICI, new SujetInstitutionnel(EMETTEUR,
                    "sub-autre"), "u7kq-3mpx-9w", banc.maintenant.get()));
            ActiverParIdentiteNumerique.Depart depart = commencer(recue);
            attester("bon", "sub-rita", "loa2");

            assertThatThrownBy(() -> achever(depart, "bon")).isInstanceOf(IdentiteNumeriqueDejaLiee.class);
        }

        @Test
        @DisplayName("identité qui ouvre déjà un compte de l'établissement : refusée, l'invitation reste active")
        void identiteDejaLiee() {
            banc.identiteNumerique.lier(new LiaisonALIdentiteNumerique(ICI, new SujetInstitutionnel(EMETTEUR,
                    "sub-rita"), "autre-compte", banc.maintenant.get()));
            ActiverParIdentiteNumerique.Depart depart = commencer(inviterRita());
            attester("bon", "sub-rita", "loa3");

            assertThatThrownBy(() -> achever(depart, "bon")).isInstanceOf(IdentiteNumeriqueDejaLiee.class);
            assertThat(premiere().etatA(banc.maintenant.get())).isEqualTo(EtatDeLInvitation.ACTIVE);
        }

        @Test
        @DisplayName("garantie sous le minimum, ou absente : aucune liaison, l'invitation reste active")
        void garantieInsuffisante() {
            ActiverParIdentiteNumerique.Depart depart = commencer(inviterRita());
            attester("faible", "sub-rita", "loa1");
            attester("aucune", "sub-rita", null);

            assertThatThrownBy(() -> achever(depart, "faible")).isInstanceOf(GarantieDIdentiteInsuffisante.class);
            assertThatThrownBy(() -> achever(depart, "aucune")).isInstanceOf(GarantieDIdentiteInsuffisante.class);
            assertThat(banc.identiteNumerique.liaisons()).isEmpty();
            assertThat(premiere().etatA(banc.maintenant.get())).isEqualTo(EtatDeLInvitation.ACTIVE);
        }

        @Test
        @DisplayName("retour falsifié, échu, sans activation retenue ou sans code; jeton refusé : rien n'est lié")
        void retoursRefuses() {
            ActiverParIdentiteNumerique.Depart depart = commencer(inviterRita());
            attester("bon", "sub-rita", "loa3");
            ActiverParIdentiteNumerique activer = banc.activerParIdentiteNumerique;
            String etat = depart.enCours().demande().etat();

            assertThatThrownBy(() -> activer.achever("bon", "autre", depart.enCours())).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> activer.achever("bon", etat, null)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> activer.achever("bon", etat, new ActiverParIdentiteNumerique.EnCours(
                    depart.enCours().jeton(), null))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> activer.achever(null, etat, depart.enCours())).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> activer.achever(" ", etat, depart.enCours())).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> activer.achever("inconnu", etat, depart.enCours()))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("n'a pas confirmé");
            banc.avancer(DemandeDeFederation.VALIDITE);
            assertThatThrownBy(() -> activer.achever("bon", etat, depart.enCours())).isInstanceOf(AccesRefuse.class);

            assertThat(banc.identiteNumerique.liaisons()).isEmpty();
            assertThat(banc.authentifications).anyMatch(ligne -> ligne.contains("jeton refusé : SIGNATURE_INVALIDE"));
        }

        @Test
        @DisplayName("invitation révoquée pendant l'aller-retour, ou fournisseur désactivé : rien n'est lié")
        void closeEntreTemps() {
            ActiverParIdentiteNumerique.Depart depart = commencer(inviterRita());
            attester("bon", "sub-rita", "loa3");
            premiere().revoquer("inf.julie", banc.maintenant.get());

            assertThatThrownBy(() -> achever(depart, "bon")).isInstanceOf(ActivationRefusee.class);
            assertThat(banc.authentifications).anyMatch(ligne -> ligne.contains("invitation close au retour"));

            banc.identiteNumerique.enregistrer(federation("id.exemple", false));
            assertThatThrownBy(() -> achever(depart, "bon")).isInstanceOf(IdentiteNumeriqueNonOfferte.class);
            assertThat(banc.identiteNumerique.liaisons()).isEmpty();
        }

        @Test
        @DisplayName("fiche disparue entre-temps : même refus, aucun compte")
        void ficheAbsente() {
            InvitationEmise orpheline = InvitationAuPortailDeLUsager.emettre(
                    new InvitationAuPortailDeLUsager.Destination(new IdentifiantUsager(UUID.randomUUID()), ICI,
                            Optional.empty()),
                    new InvitationAuPortailDeLUsager.Emission("inf.julie", banc.maintenant.get(),
                            DureeDeLInvitation.parDefaut()), nombre -> new byte[nombre]);
            banc.invitations.enregistrer(orpheline.invitation());
            DemandeDeFederation demande = new DemandeDeFederation(ICI, "e".repeat(40), "n".repeat(40), "v".repeat(43),
                    DemandeDeFederation.Invite.CONNEXION, banc.maintenant.get(), null);
            attester("bon", "sub-orphelin", "loa3");

            assertThatThrownBy(() -> banc.activerParIdentiteNumerique.achever("bon", demande.etat(),
                    new ActiverParIdentiteNumerique.EnCours(EmpreinteDeSecret.de(orpheline.jeton().valeur()), demande)))
                    .isInstanceOf(ActivationRefusee.class);
            assertThat(banc.identiteNumerique.liaisons()).isEmpty();
        }

        @Test
        @DisplayName("la voie tient dans la colonne « voie » du journal (32), sans quoi un refus devient une panne")
        void voieDuJournal() {
            assertThat(ActiverParIdentiteNumerique.VOIE).hasSizeLessThanOrEqualTo(32);
        }

        @Test
        @DisplayName("le délai de l'aller-retour est celui d'une demande de fédération")
        void delai() {
            assertThat(DemandeDeFederation.VALIDITE).isEqualTo(Duration.ofMinutes(10));
        }
    }
}
