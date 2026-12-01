package ca.vinaitsolution.telesoin.domain.tournee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Addenda 1, Q24 — critères 4.8, 6.8 et 6.9 du Devis (ADR-0171) : une note signée hors ligne n'est reçue que si
 * celui qui la transmet l'a signée, à un instant plausible, sur le contenu reçu; son attestation garde les deux
 * instants, celui de l'appareil et celui du serveur.
 */
@DisplayName("Note signée hors ligne (addenda 1 Q24, critères 4.8, 6.8, 6.9)")
class NoteSigneeHorsLigneTest {

    static final UUID OCCURRENCE = UUID.fromString("0b0e5a4e-6f43-4c8a-9d4e-1c3b2a7f9e01");
    static final UUID TYPE = UUID.fromString("7c1d2e3f-4a5b-4c6d-8e9f-0a1b2c3d4e5f");
    static final Instant REALISEE_A = Instant.parse("2026-11-20T14:00:00Z");
    static final Instant SIGNEE_A = Instant.parse("2026-11-20T14:05:30.250Z");
    static final String TEXTE = "Bain donné, peau intacte.\nÀ revoir jeudi.";
    static final String SIGNATAIRE = "inf.tremblay";
    /**
     * Le vecteur partagé avec l'application mobile ({@code signature-hors-ligne.test.ts}) : les deux côtés calculent
     * cette empreinte pour ces entrées, sans quoi aucune note signée sur l'appareil ne serait reçue.
     */
    static final String EMPREINTE = "c202c702d808765d68e7450d100abccfb4fa0a7457ca5130decb26c52d0864a6";
    static final Instant RECUE_A = Instant.parse("2026-11-21T08:00:00Z");

    static NoteSigneeHorsLigne note(String texte, String signataire, Instant signeeA) {
        return new NoteSigneeHorsLigne(OCCURRENCE, TYPE, 45, REALISEE_A, texte,
                SignatureHorsLigne.de(signataire, signeeA, EMPREINTE));
    }

    static NoteSigneeHorsLigne signee() {
        return note(TEXTE, SIGNATAIRE, SIGNEE_A);
    }

    private static String cle(Throwable refus) {
        return ((RegleMetierViolee) refus).motif().map(MotifDeRefus::cle).orElseThrow();
    }

    @Nested
    @DisplayName("contenu canonique et empreinte")
    class Canonique {

        @Test
        @DisplayName("la forme est fixe, versionnée, les instants en millisecondes, le texte en dernier")
        void forme() {
            assertThat(signee().contenuCanonique()).isEqualTo("""
                    telesoin/note-hors-ligne/v1
                    occurrence=0b0e5a4e-6f43-4c8a-9d4e-1c3b2a7f9e01
                    type=7c1d2e3f-4a5b-4c6d-8e9f-0a1b2c3d4e5f
                    dureeMinutes=45
                    realiseeA=1795183200000
                    signataire=inf.tremblay
                    signeeA=1795183530250
                    resume=Bain donné, peau intacte.
                    À revoir jeudi.""");
        }

        @Test
        @DisplayName("l'empreinte du vecteur partagé avec l'appareil est celle que le serveur recalcule")
        void vecteurPartage() {
            assertThat(EmpreinteDuContenu.de(signee().contenuCanonique()).hex()).isEqualTo(EMPREINTE);
            assertThatCode(() -> signee().exigerIntegre(SIGNATAIRE, RECUE_A)).doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("vérification à la réception")
    class Verification {

        @Test
        @DisplayName("un texte modifié après la signature est refusé sous sa clé")
        void texteModifie() {
            assertThatThrownBy(() -> note(TEXTE + " ", SIGNATAIRE, SIGNEE_A).exigerIntegre(SIGNATAIRE, RECUE_A))
                    .satisfies(refus -> assertThat(cle(refus))
                            .isEqualTo("refus.domaine.tournee.empreinte-de-la-note-differente"));
        }

        @Test
        @DisplayName("la durée, l'instant, le type ou l'occurrence changés sont refusés : tout le contenu est signé")
        void autresChamps() {
            SignatureHorsLigne signature = SignatureHorsLigne.de(SIGNATAIRE, SIGNEE_A, EMPREINTE);
            assertThatThrownBy(() -> new NoteSigneeHorsLigne(OCCURRENCE, TYPE, 46, REALISEE_A, TEXTE, signature)
                    .exigerIntegre(SIGNATAIRE, RECUE_A)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new NoteSigneeHorsLigne(OCCURRENCE, UUID.randomUUID(), 45, REALISEE_A, TEXTE,
                    signature).exigerIntegre(SIGNATAIRE, RECUE_A)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new NoteSigneeHorsLigne(UUID.randomUUID(), TYPE, 45, REALISEE_A, TEXTE,
                    signature).exigerIntegre(SIGNATAIRE, RECUE_A)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new NoteSigneeHorsLigne(OCCURRENCE, TYPE, 45, REALISEE_A.plusMillis(1), TEXTE,
                    signature).exigerIntegre(SIGNATAIRE, RECUE_A)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("l'instant déclaré par l'appareil fait partie du contenu signé : on ne le recule pas après coup")
        void instantSigne() {
            assertThatThrownBy(() -> note(TEXTE, SIGNATAIRE, SIGNEE_A.minusSeconds(60))
                    .exigerIntegre(SIGNATAIRE, RECUE_A))
                    .satisfies(refus -> assertThat(cle(refus))
                            .isEqualTo("refus.domaine.tournee.empreinte-de-la-note-differente"));
        }

        @Test
        @DisplayName("seul le signataire transmet sa note, sous sa propre session")
        void autreExpediteur() {
            assertThatThrownBy(() -> signee().exigerIntegre("inf.gagnon", RECUE_A))
                    .hasMessage("Cette note a été signée par inf.tremblay : seule cette personne peut la transmettre.")
                    .satisfies(refus -> assertThat(cle(refus))
                            .isEqualTo("refus.domaine.tournee.signataire-autre-que-l-expediteur"));
        }

        @Test
        @DisplayName("horloge de l'appareil : une signature datée au-delà de cinq minutes dans l'avenir est refusée")
        void avenir() {
            Instant juste = SIGNEE_A.minus(OperationDeTerrain.DERIVE_TOLEREE);
            assertThatCode(() -> signee().exigerIntegre(SIGNATAIRE, juste)).doesNotThrowAnyException();
            assertThatThrownBy(() -> signee().exigerIntegre(SIGNATAIRE, juste.minusMillis(1)))
                    .satisfies(refus -> assertThat(cle(refus))
                            .isEqualTo("refus.domaine.tournee.signature-datee-dans-l-avenir"));
        }

        @Test
        @DisplayName("horloge de l'appareil : une signature antérieure à l'intervention, au-delà de la dérive, est "
                + "refusée")
        void avantLIntervention() {
            Instant limite = REALISEE_A.minus(OperationDeTerrain.DERIVE_TOLEREE);
            assertThatThrownBy(() -> note(TEXTE, SIGNATAIRE, limite.minusMillis(1)).exigerIntegre(SIGNATAIRE,
                    RECUE_A)).satisfies(refus -> assertThat(cle(refus))
                    .isEqualTo("refus.domaine.tournee.signature-anterieure-a-l-intervention"));
            assertThatThrownBy(() -> note(TEXTE, SIGNATAIRE, limite).exigerIntegre(SIGNATAIRE, RECUE_A))
                    .as("à la limite, l'instant est admis : seule l'empreinte diffère")
                    .satisfies(refus -> assertThat(cle(refus))
                            .isEqualTo("refus.domaine.tournee.empreinte-de-la-note-differente"));
        }
    }

    @Nested
    @DisplayName("forme de la signature")
    class Forme {

        @Test
        @DisplayName("une empreinte qui n'est pas 64 chiffres hexadécimaux minuscules est refusée sous sa clé")
        void empreinteMalFormee() {
            for (String mauvaise : new String[] {null, "abc", EMPREINTE.toUpperCase(), EMPREINTE + "0"}) {
                assertThatThrownBy(() -> SignatureHorsLigne.de(SIGNATAIRE, SIGNEE_A, mauvaise))
                        .satisfies(refus -> assertThat(cle(refus))
                                .isEqualTo("refus.domaine.tournee.empreinte-de-signature-mal-formee"));
            }
        }

        @Test
        @DisplayName("une signature nomme son signataire, son instant et son empreinte")
        void incomplete() {
            EmpreinteDuContenu empreinte = new EmpreinteDuContenu(EMPREINTE);
            String trop = "x".repeat(SignatureHorsLigne.SIGNATAIRE_MAXIMAL + 1);
            for (Runnable construction : new Runnable[] {
                () -> new SignatureHorsLigne(null, SIGNEE_A, empreinte),
                () -> new SignatureHorsLigne(" ", SIGNEE_A, empreinte),
                () -> new SignatureHorsLigne(trop, SIGNEE_A, empreinte),
                () -> new SignatureHorsLigne(SIGNATAIRE, null, empreinte),
                () -> new SignatureHorsLigne(SIGNATAIRE, SIGNEE_A, null)}) {
                assertThatThrownBy(construction::run).satisfies(refus -> assertThat(cle(refus))
                        .isEqualTo("refus.domaine.tournee.signature-hors-ligne-incomplete"));
            }
            assertThat(new SignatureHorsLigne("x".repeat(SignatureHorsLigne.SIGNATAIRE_MAXIMAL), SIGNEE_A, empreinte)
                    .signataire()).hasSize(SignatureHorsLigne.SIGNATAIRE_MAXIMAL);
        }

        @Test
        @DisplayName("une note signée porte son occurrence, son type, son texte, son instant et sa signature")
        void noteIncomplete() {
            SignatureHorsLigne signature = SignatureHorsLigne.de(SIGNATAIRE, SIGNEE_A, EMPREINTE);
            for (Runnable construction : new Runnable[] {
                () -> new NoteSigneeHorsLigne(null, TYPE, 45, REALISEE_A, TEXTE, signature),
                () -> new NoteSigneeHorsLigne(OCCURRENCE, null, 45, REALISEE_A, TEXTE, signature),
                () -> new NoteSigneeHorsLigne(OCCURRENCE, TYPE, 45, null, TEXTE, signature),
                () -> new NoteSigneeHorsLigne(OCCURRENCE, TYPE, 45, REALISEE_A, null, signature),
                () -> new NoteSigneeHorsLigne(OCCURRENCE, TYPE, 45, REALISEE_A, TEXTE, null)}) {
                assertThatThrownBy(construction::run).satisfies(refus -> assertThat(cle(refus))
                        .isEqualTo("refus.domaine.tournee.note-signee-incomplete"));
            }
        }
    }

    @Nested
    @DisplayName("attestation conservée")
    class Attestation {

        static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("ICI");
        static final IdentifiantUsager LOUISE = new IdentifiantUsager(UUID.randomUUID());

        static AttestationDeSignatureHorsLigne attestation(SignatureHorsLigne signature, Instant recueA) {
            return new AttestationDeSignatureHorsLigne(UUID.randomUUID(), ICI, LOUISE, UUID.randomUUID(),
                    UUID.randomUUID(), signature, recueA);
        }

        @Test
        @DisplayName("elle garde l'instant déclaré et celui de la réception; le délai se lit entre les deux")
        void deuxInstants() {
            AttestationDeSignatureHorsLigne attestation = attestation(signee().signature(), RECUE_A);

            assertThat(attestation.signature().signeeA()).isEqualTo(SIGNEE_A);
            assertThat(attestation.recueA()).isEqualTo(RECUE_A);
            assertThat(attestation.delaiDeTransmission()).isEqualTo(Duration.between(SIGNEE_A, RECUE_A));
        }

        @Test
        @DisplayName("une horloge d'appareil en avance, dans la dérive tolérée, donne un délai nul")
        void horlogeEnAvance() {
            assertThat(attestation(signee().signature(), SIGNEE_A.minusSeconds(60)).delaiDeTransmission())
                    .isEqualTo(Duration.ZERO);
            assertThatThrownBy(() -> attestation(signee().signature(),
                    SIGNEE_A.minus(OperationDeTerrain.DERIVE_TOLEREE).minusMillis(1)))
                    .satisfies(refus -> assertThat(cle(refus))
                            .isEqualTo("refus.domaine.tournee.signature-datee-dans-l-avenir"));
        }

        @Test
        @DisplayName("elle désigne l'établissement, l'usager, la note, la saisie, la signature et la réception")
        void incomplete() {
            SignatureHorsLigne signature = signee().signature();
            UUID id = UUID.randomUUID();
            for (Runnable construction : new Runnable[] {
                () -> new AttestationDeSignatureHorsLigne(null, ICI, LOUISE, id, id, signature, RECUE_A),
                () -> new AttestationDeSignatureHorsLigne(id, null, LOUISE, id, id, signature, RECUE_A),
                () -> new AttestationDeSignatureHorsLigne(id, ICI, null, id, id, signature, RECUE_A),
                () -> new AttestationDeSignatureHorsLigne(id, ICI, LOUISE, null, id, signature, RECUE_A),
                () -> new AttestationDeSignatureHorsLigne(id, ICI, LOUISE, id, null, signature, RECUE_A),
                () -> new AttestationDeSignatureHorsLigne(id, ICI, LOUISE, id, id, null, RECUE_A),
                () -> new AttestationDeSignatureHorsLigne(id, ICI, LOUISE, id, id, signature, null)}) {
                assertThatThrownBy(construction::run).satisfies(refus -> assertThat(cle(refus))
                        .isEqualTo("refus.domaine.tournee.attestation-hors-ligne-incomplete"));
            }
        }
    }
}
