package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@DisplayName("Invitation au portail de l'usager ou d'un proche (US-642, ADR-0244)")
class InvitationAuPortailDeLUsagerTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-12T15:00:00Z");
    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager RITA = new IdentifiantUsager(UUID.fromString(
            "00000642-0000-4000-8000-000000000001"));
    private static final ProcheInvite MARC = new ProcheInvite("  Marc Boucher ", PorteeConsentement.consultationSeule(),
            new IdentifiantValeur(new UUID(0x4A, 1)));

    /** Un aléa d'essai : chaque tirage rend des octets qui se suivent, et diffèrent d'un tirage à l'autre. */
    private static AleaDesInvitations aleaSequentiel() {
        int[] compteur = {0};
        return nombre -> {
            byte[] octets = new byte[nombre];
            for (int rang = 0; rang < nombre; rang++) {
                octets[rang] = (byte) compteur[0]++;
            }
            return octets;
        };
    }

    private static InvitationEmise emettre(Optional<ProcheInvite> proche) {
        return InvitationAuPortailDeLUsager.emettre(new InvitationAuPortailDeLUsager.Destination(RITA, ICI, proche),
                new InvitationAuPortailDeLUsager.Emission("inf.julie", MAINTENANT, DureeDeLInvitation.parDefaut()),
                aleaSequentiel());
    }

    @Nested
    @DisplayName("émission")
    class Emission {

        @Test
        @DisplayName("l'invitation de l'usager échoit 72 h plus tard, active d'ici là, et ne garde que des empreintes")
        void invitationDeLUsager() {
            InvitationEmise emise = emettre(Optional.empty());
            InvitationAuPortailDeLUsager invitation = emise.invitation();

            assertThat(invitation.nature()).isEqualTo(NatureDInvitation.USAGER);
            assertThat(invitation.usager()).isEqualTo(RITA);
            assertThat(invitation.etablissement()).isEqualTo(ICI);
            assertThat(invitation.proche()).isEmpty();
            assertThat(invitation.cycle()).isEqualTo(new InvitationAuPortailDeLUsager.Cycle(MAINTENANT,
                    MAINTENANT.plus(Duration.ofHours(72)), "inf.julie", null, null, null));
            assertThat(invitation.etatA(MAINTENANT)).isEqualTo(EtatDeLInvitation.ACTIVE);
            assertThat(invitation.etatA(MAINTENANT.plus(Duration.ofHours(72)))).isEqualTo(EtatDeLInvitation.ECHUE);
            assertThat(invitation.secrets().jeton()).isEqualTo(emise.jeton().empreinte());
            assertThat(invitation.secrets().code()).isEqualTo(emise.code().empreinte(invitation.identifiant()));
            assertThat(invitation.secrets().jeton().correspondA(emise.jeton().valeur())).isTrue();
        }

        @Test
        @DisplayName("l'identifiant est un UUID de version 4 tiré de l'aléa")
        void identifiantAleatoire() {
            UUID identifiant = emettre(Optional.empty()).invitation().identifiant();

            assertThat(identifiant.version()).isEqualTo(4);
            assertThat(identifiant.variant()).isEqualTo(2);
        }

        @Test
        @DisplayName("le jeton porte 128 bits en base 64 pour adresse, le code 8 signes sans ambiguïté")
        void secretsEnClair() {
            InvitationEmise emise = emettre(Optional.empty());

            assertThat(emise.jeton().valeur()).hasSize(22).matches("[A-Za-z0-9_-]+");
            assertThat(emise.code().valeur()).hasSize(8).matches("[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]+");
            assertThat(emise.jeton()).hasToString("JetonDInvitation[masqué]");
            assertThat(emise.code()).hasToString("CodeDeRemise[masqué]");
        }

        @Test
        @DisplayName("l'invitation d'un proche porte son nom et la portée promise")
        void invitationDUnProche() {
            InvitationAuPortailDeLUsager invitation = emettre(Optional.of(MARC)).invitation();

            assertThat(invitation.nature()).isEqualTo(NatureDInvitation.PROCHE);
            assertThat(invitation.proche()).hasValueSatisfying(proche -> {
                assertThat(proche.nom()).isEqualTo("Marc Boucher");
                assertThat(proche.portee()).isEqualTo(PorteeConsentement.consultationSeule());
            });
        }

        @Test
        @DisplayName("une invitation porte sa fiche, son établissement et son auteur")
        void destinationEtAuteurExiges() {
            assertThatThrownBy(() -> new InvitationAuPortailDeLUsager.Destination(null, ICI, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("porte sa fiche");
            assertThatThrownBy(() -> new InvitationAuPortailDeLUsager.Destination(RITA, null, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new InvitationAuPortailDeLUsager.Destination(RITA, ICI, null))
                    .isInstanceOf(RegleMetierViolee.class);
            for (String auteur : new String[] {null, " "}) {
                assertThatThrownBy(() -> InvitationAuPortailDeLUsager.emettre(
                        new InvitationAuPortailDeLUsager.Destination(RITA, ICI, Optional.empty()),
                        new InvitationAuPortailDeLUsager.Emission(auteur, MAINTENANT, DureeDeLInvitation.parDefaut()),
                        aleaSequentiel())).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("émet");
            }
        }
    }

    @Nested
    @DisplayName("révocation et état")
    class Revocation {

        @Test
        @DisplayName("révoquée, l'invitation ne vaut plus, et ne se révoque pas deux fois")
        void revoquer() {
            InvitationAuPortailDeLUsager invitation = emettre(Optional.empty()).invitation();
            invitation.revoquer("inf.julie", MAINTENANT.plusSeconds(60));

            assertThat(invitation.etatA(MAINTENANT.plusSeconds(61))).isEqualTo(EtatDeLInvitation.REVOQUEE);
            assertThat(invitation.cycle().revoqueeA()).isEqualTo(MAINTENANT.plusSeconds(60));
            assertThat(invitation.cycle().revoqueePar()).isEqualTo("inf.julie");
            assertThatThrownBy(() -> invitation.revoquer("inf.julie", MAINTENANT.plusSeconds(90)))
                    .isInstanceOf(InvitationNonActive.class);
        }

        @Test
        @DisplayName("échue, elle ne se révoque plus")
        void echueNonRevocable() {
            InvitationAuPortailDeLUsager invitation = emettre(Optional.empty()).invitation();

            assertThatThrownBy(() -> invitation.revoquer("inf.julie", MAINTENANT.plus(Duration.ofDays(4))))
                    .isInstanceOf(InvitationNonActive.class);
        }

        @Test
        @DisplayName("reconstituée consommée, elle l'est, même révoquée et échue")
        void consommee() {
            InvitationAuPortailDeLUsager emise = emettre(Optional.empty()).invitation();
            InvitationAuPortailDeLUsager.Cycle cycle = emise.cycle();
            InvitationAuPortailDeLUsager relue = InvitationAuPortailDeLUsager.reconstituer(emise.identifiant(),
                    new InvitationAuPortailDeLUsager.Destination(RITA, ICI, Optional.empty()), emise.secrets(),
                    new InvitationAuPortailDeLUsager.Cycle(cycle.emiseA(), cycle.echeance(), cycle.emisePar(),
                            MAINTENANT.plusSeconds(5), "inf.julie", MAINTENANT.plusSeconds(1)));

            assertThat(relue.etatA(MAINTENANT.plus(Duration.ofDays(9)))).isEqualTo(EtatDeLInvitation.CONSOMMEE);
        }
    }

    @Nested
    @DisplayName("une seule invitation active de l'usager par fiche")
    class UneSeuleActive {

        @Test
        @DisplayName("une invitation active de l'usager refuse la suivante")
        void refuseLaSeconde() {
            List<InvitationAuPortailDeLUsager> deLaFiche = List.of(emettre(Optional.empty()).invitation());

            assertThatThrownBy(() -> InvitationAuPortailDeLUsager.exigerAucuneInvitationActiveDeLUsager(deLaFiche, MAINTENANT))
                    .isInstanceOf(InvitationDejaActive.class).hasMessageContaining("révoquez-la");
        }

        @Test
        @DisplayName("une invitation échue ou révoquée, ou celles des proches, ne bloquent rien")
        void autresNeBloquentPas() {
            InvitationAuPortailDeLUsager revoquee = emettre(Optional.empty()).invitation();
            revoquee.revoquer("inf.julie", MAINTENANT);
            List<InvitationAuPortailDeLUsager> deLaFiche = List.of(revoquee, emettre(Optional.of(MARC)).invitation());

            InvitationAuPortailDeLUsager.exigerAucuneInvitationActiveDeLUsager(deLaFiche, MAINTENANT);
            InvitationAuPortailDeLUsager.exigerAucuneInvitationActiveDeLUsager(
                    List.of(emettre(Optional.empty()).invitation()), MAINTENANT.plus(Duration.ofDays(3)));
        }
    }

    @Nested
    @DisplayName("valeurs")
    class Valeurs {

        @Test
        @DisplayName("la durée va d'une heure à sept jours, 72 h par défaut")
        void duree() {
            assertThat(DureeDeLInvitation.parDefaut().duree()).isEqualTo(Duration.ofHours(72));
            assertThat(DureeDeLInvitation.enHeures(1).duree()).isEqualTo(Duration.ofHours(1));
            assertThat(DureeDeLInvitation.enHeures(168).duree()).isEqualTo(Duration.ofDays(7));
            assertThatThrownBy(() -> DureeDeLInvitation.enHeures(0)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("de 1 à 168 heures");
            assertThatThrownBy(() -> DureeDeLInvitation.enHeures(169)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DureeDeLInvitation(null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("le proche invité porte un nom, une portée et un type")
        void procheInvite() {
            IdentifiantValeur type = new IdentifiantValeur(UUID.randomUUID());
            PorteeConsentement portee = PorteeConsentement.soutienComplet();
            for (String nom : new String[] {null, "  ", "x".repeat(129)}) {
                assertThatThrownBy(() -> new ProcheInvite(nom, portee, type)).isInstanceOf(RegleMetierViolee.class)
                        .hasMessageContaining("nom du proche");
            }
            assertThat(new ProcheInvite("x".repeat(128), portee, type).nom()).hasSize(128);
            assertThatThrownBy(() -> new ProcheInvite("Marc", null, type)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("portée");
            assertThatThrownBy(() -> new ProcheInvite("Marc", portee, null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("l'empreinte compte 64 signes hexadécimaux et compare sans court-circuit")
        void empreinte() {
            EmpreinteDeSecret empreinte = EmpreinteDeSecret.de("abc");

            assertThat(empreinte.hexadecimal())
                    .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
            assertThat(empreinte.correspondA("abc")).isTrue();
            assertThat(empreinte.correspondA("abd")).isFalse();
            assertThatThrownBy(() -> EmpreinteDeSecret.condenser("SHA-INCONNU", "abc"))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("SHA-INCONNU");
            for (String forme : new String[] {null, "abc", "BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD"}) {
                assertThatThrownBy(() -> new EmpreinteDeSecret(forme)).isInstanceOf(RegleMetierViolee.class);
            }
        }

        @Test
        @DisplayName("le code de remise couvre tout l'alphabet, sans biais, et son empreinte est salée de l'invitation")
        void codeDeRemise() {
            Set<Character> vus = new HashSet<>();
            AleaDesInvitations alea = aleaSequentiel();
            for (int tirage = 0; tirage < 32; tirage++) {
                CodeDeRemise.tirer(alea).valeur().chars().forEach(signe -> vus.add((char) signe));
            }
            CodeDeRemise code = new CodeDeRemise("ABCD2345");

            assertThat(vus).hasSize(32);
            assertThat(code.empreinte(UUID.randomUUID())).isNotEqualTo(code.empreinte(UUID.randomUUID()));
        }

        @Test
        @DisplayName("les secrets d'une invitation sont exigés")
        void secretsExiges() {
            EmpreinteDeSecret empreinte = EmpreinteDeSecret.de("x");
            assertThatThrownBy(() -> new InvitationAuPortailDeLUsager.Secrets(null, empreinte))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new InvitationAuPortailDeLUsager.Secrets(empreinte, null))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new InvitationAuPortailDeLUsager.Emission("inf.julie", null, DureeDeLInvitation.parDefaut()))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new InvitationAuPortailDeLUsager.Emission("inf.julie", MAINTENANT, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    static Stream<RuntimeException> refus() {
        return Stream.of(new InvitationDejaActive(), new InvitationNonActive(), new CompteDUsagerDejaOuvert(),
                new CompteDeProcheIntrouvable(), new ProcheDejaLie(), new FinalitePortailAbsente(),
                new AucunTypeDeProcheAidant(), new InvitationIntrouvable(), new ProcheLieIntrouvable(),
                new PortailNonConsenti("Portail de l'usager"));
    }

    @ParameterizedTest
    @MethodSource("refus")
    @DisplayName("chaque refus est typé, traduisible et rédigé")
    void refusTraduisibles(RuntimeException refus) {
        assertThat(refus).isInstanceOfAny(RegleMetierViolee.class, RessourceIntrouvable.class);
        assertThat(refus.getMessage()).isNotBlank();
        assertThat(((ca.vinaitsolution.telesoin.domain.partage.RefusMotive) refus).motif())
                .hasValueSatisfying(motif -> assertThat(motif.cle()).startsWith("refus.domaine.usager."));
    }
}
