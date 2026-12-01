package ca.vinaitsolution.telesoin.application.tournee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.tournee.AttestationDeSignatureHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.DepotOperationsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.IssueDeLOperation;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.NoteSigneeHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.OccurrencesDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue;
import ca.vinaitsolution.telesoin.domain.tournee.SignatureHorsLigne;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Addenda 1, Q24 — critères 4.8, 6.8 et 6.9 du Devis (ADR-0171) : la synchronisation vérifie la note signée hors
 * ligne avant de rien rejouer, la consigne, puis conserve son attestation; un écart refuse le lot entier sous sa clé,
 * et l'appareil garde sa file.
 */
@DisplayName("Note signée hors ligne : vérification et attestation à la synchronisation (addenda 1 Q24)")
class NoteSigneeHorsLigneApplicationTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("ICI");
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final IdentifiantUsager JEANNE = new IdentifiantUsager(UUID.randomUUID());
    private static final UUID VISITE = UUID.randomUUID();
    private static final UUID TYPE = UUID.randomUUID();
    private static final String SIGNATAIRE = "inf.terrain";
    private static final CalendrierDesEtablissements CALENDRIER =
            etablissement -> Clock.fixed(MAINTENANT, ZoneId.of("America/Toronto"));

    private final List<String> notes = new ArrayList<>();
    private final Map<UUID, OperationRecue> journal = new HashMap<>();
    private final UUID noteConsignee = UUID.randomUUID();
    private SynchroniserLesSaisies synchroniser;

    private static ContexteAutorisation comme(String utilisateur, String... permissions) {
        return new ContexteAutorisation(utilisateur, ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT),
                Set.of(permissions));
    }

    private static ContexteAutorisation intervenante() {
        return comme(SIGNATAIRE, SynchroniserLesSaisies.SYNCHRONISER);
    }

    /** La signature que l'appareil aurait apposée sur ce contenu, à cet instant. */
    static SignatureDeTerrain signer(String texte, String signataire, Instant signeeA) {
        String zero = "0".repeat(64);
        NoteSigneeHorsLigne brouillon = new NoteSigneeHorsLigne(VISITE, TYPE, 45, MAINTENANT.minusSeconds(3600), texte,
                SignatureHorsLigne.de(signataire, signeeA, zero));
        return new SignatureDeTerrain(signataire, signeeA, EmpreinteDuContenu.de(brouillon.contenuCanonique()).hex());
    }

    private static CommandeDeSaisie note(UUID client, String texte, SignatureDeTerrain signature) {
        return new CommandeDeSaisie(new OperationDeTerrain(client, NatureDOperation.NOTE_D_INTERVENTION, VISITE, 0,
                MAINTENANT.minusSeconds(1800)), null,
                new SaisieDeNote(TYPE, texte, 45, MAINTENANT.minusSeconds(3600), signature));
    }

    private static CommandeDeSaisie signee(UUID client) {
        return note(client, "Bain donné.", signer("Bain donné.", SIGNATAIRE, MAINTENANT.minusSeconds(1800)));
    }

    private static String cle(Throwable refus) {
        return ((RegleMetierViolee) refus).motif().map(MotifDeRefus::cle).orElseThrow();
    }

    private final AttestationsHorsLigneEnMemoire attestations = new AttestationsHorsLigneEnMemoire();

    @BeforeEach
    void preparer() {
        OccurrencesDeTerrain occurrences = new OccurrencesDeTerrain() {
            @Override
            public Optional<IdentifiantUsager> usagerDe(ContexteAutorisation contexte, UUID occurrence) {
                return Optional.of(JEANNE);
            }

            @Override
            public int versionDuService(ContexteAutorisation contexte, UUID occurrence) {
                return 0;
            }
        };
        DepotOperationsDeTerrain operations = new DepotOperationsDeTerrain() {
            @Override
            public Optional<OperationRecue> recue(OperationRecue.Emetteur emetteur, UUID identifiantClient) {
                return Optional.ofNullable(journal.get(identifiantClient));
            }

            @Override
            public void consigner(OperationRecue recue) {
                journal.put(recue.operation().identifiantClient(), recue);
            }
        };
        UniteDeTravail directe = new UniteDeTravail() {
            @Override
            public <T> T executer(Supplier<T> travail) {
                return travail.get();
            }
        };
        synchroniser = new SynchroniserLesSaisies(new SynchroniserLesSaisies.Rejeu(occurrences,
                (contexte, occurrence, saisie) -> notes.add("confirmation"),
                (contexte, usager, saisie) -> {
                    notes.add(saisie.resume());
                    return noteConsignee.toString();
                }, FormulairesDeTerrain.AUCUN, (contexte, occurrence, libelle, client) -> client,
                new ConserverLesSignaturesHorsLigne(attestations)), operations,
                new SynchroniserLesSaisies.Moyens(directe, CALENDRIER, UUID::randomUUID));
    }

    @Nested
    @DisplayName("à la synchronisation")
    class ALaSynchronisation {

        @Test
        @DisplayName("la note signée est consignée, et son attestation conservée avec les deux instants")
        void consigneeEtAttestee() {
            UUID client = UUID.randomUUID();

            var resultat = synchroniser.synchroniser(intervenante(), List.of(signee(client))).resultats().getFirst();

            assertThat(resultat.issue()).isEqualTo(IssueDeLOperation.APPLIQUEE);
            assertThat(notes).containsExactly("Bain donné.");
            AttestationDeSignatureHorsLigne attestation = attestations.deLaNote(ICI, noteConsignee).orElseThrow();
            assertThat(attestation.usager()).isEqualTo(JEANNE);
            assertThat(attestation.identifiantClient()).isEqualTo(client);
            assertThat(attestation.signature().signataire()).isEqualTo(SIGNATAIRE);
            assertThat(attestation.signature().signeeA()).isEqualTo(MAINTENANT.minusSeconds(1800));
            assertThat(attestation.recueA()).isEqualTo(MAINTENANT);
        }

        @Test
        @DisplayName("une note non signée, comme celles d'un appareil antérieur, est consignée sans attestation")
        void nonSignee() {
            synchroniser.synchroniser(intervenante(), List.of(note(UUID.randomUUID(), "Sans signature", null)));

            assertThat(notes).containsExactly("Sans signature");
            assertThat(attestations.estVide()).isTrue();
        }

        @Test
        @DisplayName("un contenu modifié après la signature refuse le lot entier, avant que rien n'y soit rejoué")
        void contenuModifie() {
            CommandeDeSaisie alteree = note(UUID.randomUUID(), "Bain donné, plaie au talon.",
                    signer("Bain donné.", SIGNATAIRE, MAINTENANT.minusSeconds(1800)));

            assertThatThrownBy(() -> synchroniser.synchroniser(intervenante(),
                    List.of(signee(UUID.randomUUID()), alteree)))
                    .satisfies(refus -> assertThat(cle(refus))
                            .isEqualTo("refus.domaine.tournee.empreinte-de-la-note-differente"));
            assertThat(notes).as("rien n'est rejoué du lot").isEmpty();
            assertThat(journal).as("rien n'est inscrit : l'appareil garde sa file").isEmpty();
            assertThat(attestations.estVide()).isTrue();
        }

        @Test
        @DisplayName("session échue puis rouverte : la même personne transmet sa note, qui est reçue")
        void sessionRouverte() {
            CommandeDeSaisie hier = note(UUID.randomUUID(), "Visite d'hier.", signer("Visite d'hier.", SIGNATAIRE,
                    MAINTENANT.minusSeconds(3000)));

            assertThat(synchroniser.synchroniser(intervenante(), List.of(hier)).resultats().getFirst().issue())
                    .isEqualTo(IssueDeLOperation.APPLIQUEE);
            assertThat(attestations.deLaNote(ICI, noteConsignee).orElseThrow().delaiDeTransmission().toSeconds())
                    .isEqualTo(3000);
        }

        @Test
        @DisplayName("une autre personne ne transmet pas la note signée par sa collègue")
        void autrePersonne() {
            assertThatThrownBy(() -> synchroniser.synchroniser(comme("inf.gagnon",
                    SynchroniserLesSaisies.SYNCHRONISER), List.of(signee(UUID.randomUUID()))))
                    .satisfies(refus -> assertThat(cle(refus))
                            .isEqualTo("refus.domaine.tournee.signataire-autre-que-l-expediteur"));
            assertThat(notes).isEmpty();
        }

        @Test
        @DisplayName("une signature datée dans l'avenir du serveur refuse le lot : l'horloge de l'appareil est fausse")
        void horlogeEnAvance() {
            Instant avenir = MAINTENANT.plusSeconds(600);
            assertThatThrownBy(() -> synchroniser.synchroniser(intervenante(), List.of(note(UUID.randomUUID(), "x",
                    signer("x", SIGNATAIRE, avenir))))).satisfies(refus -> assertThat(cle(refus))
                    .isEqualTo("refus.domaine.tournee.signature-datee-dans-l-avenir"));
        }

        @Test
        @DisplayName("renvoyée après une réponse perdue, la note est reconnue sans seconde attestation")
        void renvoyee() {
            UUID client = UUID.randomUUID();
            synchroniser.synchroniser(intervenante(), List.of(signee(client)));

            var renvoi = synchroniser.synchroniser(intervenante(), List.of(signee(client))).resultats().getFirst();

            assertThat(renvoi.dejaRecue()).isTrue();
            assertThat(notes).hasSize(1);
            assertThat(attestations.taille()).isOne();
        }

        @Test
        @DisplayName("sans conservation branchée, une note signée n'est jamais consignée sans sa preuve")
        void sansConservation() {
            SynchroniserLesSaisies.Rejeu rejeu = new SynchroniserLesSaisies.Rejeu(null,
                    null, null, FormulairesDeTerrain.AUCUN, null);
            AttestationDeSignatureHorsLigne attestation = new AttestationDeSignatureHorsLigne(UUID.randomUUID(), ICI,
                    JEANNE, UUID.randomUUID(), UUID.randomUUID(), signer("x", SIGNATAIRE, MAINTENANT).versLeDomaine(),
                    MAINTENANT);

            assertThatThrownBy(() -> rejeu.signatures().conserver(intervenante(), JEANNE, attestation))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    @Nested
    @DisplayName("la conservation de l'attestation")
    class Conservation {

        private final ConserverLesSignaturesHorsLigne conserver = new ConserverLesSignaturesHorsLigne(attestations);

        private AttestationDeSignatureHorsLigne attestation(String signataire, IdentifiantEtablissement etablissement,
                                                            IdentifiantUsager usager) {
            return new AttestationDeSignatureHorsLigne(UUID.randomUUID(), etablissement, usager, noteConsignee,
                    UUID.randomUUID(), signer("x", signataire, MAINTENANT.minusSeconds(60)).versLeDomaine(),
                    MAINTENANT);
        }

        @Test
        @DisplayName("elle laisse au journal la note, l'empreinte et les deux instants, jamais le texte")
        void precision() {
            AttestationDeSignatureHorsLigne attestation = attestation(SIGNATAIRE, ICI, JEANNE);

            AttestationConservee conservee = conserver.conserver(intervenante(), JEANNE, attestation);

            assertThat(attestations.deLaNote(ICI, noteConsignee)).contains(attestation);
            assertThat(conservee.precisionAuJournal()).isEqualTo("note " + noteConsignee + " · empreinte SHA-256 "
                    + attestation.signature().empreinte().hex() + " · signée à " + MAINTENANT.minusSeconds(60)
                    + " selon l'appareil · reçue à " + MAINTENANT).doesNotContain("x\n");
        }

        @Test
        @DisplayName("elle ne s'écrit qu'au nom du signataire, dans son établissement, pour l'usager de la note")
        void auNomDuSignataire() {
            for (AttestationDeSignatureHorsLigne autre : List.of(attestation("inf.gagnon", ICI, JEANNE),
                    attestation(SIGNATAIRE, new IdentifiantEtablissement("AILLEURS"), JEANNE),
                    attestation(SIGNATAIRE, ICI, new IdentifiantUsager(UUID.randomUUID())))) {
                assertThatThrownBy(() -> conserver.conserver(intervenante(), JEANNE, autre))
                        .isInstanceOf(AccesRefuse.class)
                        .hasMessageContaining("qu'au nom de son signataire");
            }
            assertThat(attestations.estVide()).isTrue();
        }

        @Test
        @DisplayName("elle exige le droit de synchroniser")
        void sansDroit() {
            assertThatThrownBy(() -> conserver.conserver(comme(SIGNATAIRE), JEANNE,
                    attestation(SIGNATAIRE, ICI, JEANNE))).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("la saisie de la note")
    class Saisie {

        @Test
        @DisplayName("en clair, une note signée dit son signataire, son instant et son empreinte")
        void enClair() {
            SaisieDeNote signee = signee(UUID.randomUUID()).note();

            assertThat(signee.enClair()).contains("Bain donné.", "signée hors ligne par inf.terrain",
                    signee.signature().empreinte());
            assertThat(new SaisieDeNote(TYPE, "Sans", 5, MAINTENANT).enClair()).doesNotContain("signée");
        }

        @Test
        @DisplayName("en conflit, la forme rejouable garde la signature, et la relit à l'identique")
        void rejouable() {
            CommandeDeSaisie saisie = signee(UUID.randomUUID());

            CommandeDeSaisie relue = SaisieRejouable.decoder(saisie.operation(), SaisieRejouable.encoder(saisie));

            assertThat(relue.note()).isEqualTo(saisie.note());
            CommandeDeSaisie sans = note(UUID.randomUUID(), "Sans", null);
            assertThat(SaisieRejouable.decoder(sans.operation(), SaisieRejouable.encoder(sans)).note().signature())
                    .isNull();
        }
    }
}
