package ca.vinaitsolution.telesoin.application.tournee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 6.9 (ADR-0084) : la saisie d'un conflit se garde sous une forme qui se rejoue, champ pour champ. */
@DisplayName("Saisie rejouable d'un conflit de terrain (critère 6.9)")
class SaisieRejouableTest {

    private static final Instant SAISIE = Instant.parse("2027-03-01T14:00:00Z");

    private static OperationDeTerrain operation(NatureDOperation nature) {
        return new OperationDeTerrain(UUID.randomUUID(), nature, UUID.randomUUID(), 0, SAISIE);
    }

    @Test
    @DisplayName("une confirmation se relit telle quelle, accents, signes et champs absents compris")
    void confirmation() {
        OperationDeTerrain operation = operation(NatureDOperation.CONFIRMATION_DE_SERVICE);
        SaisieDeConfirmation complete = new SaisieDeConfirmation(UUID.randomUUID(), LocalDateTime.of(2027, 3, 1, 9, 0),
                LocalDateTime.of(2027, 3, 1, 9, 50), 50, UUID.randomUUID(), "Absent & « fâché » = 100 %");
        SaisieDeConfirmation partielle = new SaisieDeConfirmation(UUID.randomUUID(), null, null, null, null, null);

        CommandeDeSaisie relue = SaisieRejouable.decoder(operation,
                SaisieRejouable.encoder(new CommandeDeSaisie(operation, complete, null)));
        String forme = SaisieRejouable.encoder(new CommandeDeSaisie(operation, partielle, null));

        assertThat(relue.confirmation()).isEqualTo(complete);
        assertThat(relue.note()).isNull();
        assertThat(forme).startsWith("statut=").doesNotContain("&");
        assertThat(SaisieRejouable.decoder(operation, forme).confirmation()).isEqualTo(partielle);
    }

    @Test
    @DisplayName("US-620 (7.1) : le service, le lieu et les tâches réalisées se relisent, et se lisent en clair")
    void serviceLieuEtTaches() {
        OperationDeTerrain operation = operation(NatureDOperation.CONFIRMATION_DE_SERVICE);
        UUID service = UUID.randomUUID();
        UUID bain = UUID.randomUUID();
        UUID repas = UUID.randomUUID();
        SaisieDeConfirmation situee = new SaisieDeConfirmation(UUID.randomUUID(), LocalDateTime.of(2027, 3, 1, 9, 0),
                LocalDateTime.of(2027, 3, 1, 9, 50), 50, null, null, null, service, "  Chez la fille & le gendre ",
                java.util.List.of(bain, repas));

        CommandeDeSaisie relue = SaisieRejouable.decoder(operation,
                SaisieRejouable.encoder(new CommandeDeSaisie(operation, situee, null)));

        assertThat(situee.lieu()).isEqualTo("Chez la fille & le gendre");
        assertThat(relue.confirmation()).isEqualTo(situee);
        assertThat(relue.confirmation().taches()).containsExactly(bain, repas);
        assertThat(situee.enClair()).contains(", service " + service, ", lieu « Chez la fille & le gendre »",
                ", tâches [" + bain + ", " + repas + "]");
    }

    @Test
    @DisplayName("US-620 (7.1) : sans service, lieu ni tâches, la saisie garde ceux du planifié et la forme n'en dit rien")
    void sansServiceNiLieu() {
        OperationDeTerrain operation = operation(NatureDOperation.CONFIRMATION_DE_SERVICE);
        SaisieDeConfirmation vide = new SaisieDeConfirmation(UUID.randomUUID(), null, null, null, null, null, null,
                null, "   ", null);

        String forme = SaisieRejouable.encoder(new CommandeDeSaisie(operation, vide, null));

        assertThat(vide.lieu()).isNull();
        assertThat(vide.taches()).isEmpty();
        assertThat(forme).doesNotContain("service", "lieu", "taches", "modeDeRealisation");
        assertThat(vide.enClair()).doesNotContain("service", "lieu", "tâches", "mode de réalisation");
        assertThat(SaisieRejouable.decoder(operation, forme).confirmation()).isEqualTo(vide);
        assertThat(vide.modeDeRealisation()).isNull();
    }

    @Test
    @DisplayName("US-623 (Q19) : le mode de réalisation saisi hors ligne se relit, et se lit en clair")
    void modeDeRealisation() {
        OperationDeTerrain operation = operation(NatureDOperation.CONFIRMATION_DE_SERVICE);
        UUID visio = UUID.randomUUID();
        SaisieDeConfirmation saisie = new SaisieDeConfirmation(UUID.randomUUID(), LocalDateTime.of(2027, 3, 1, 9, 0),
                LocalDateTime.of(2027, 3, 1, 9, 30), 30, null, null, null, null, null, null, visio);

        CommandeDeSaisie relue = SaisieRejouable.decoder(operation,
                SaisieRejouable.encoder(new CommandeDeSaisie(operation, saisie, null)));

        assertThat(relue.confirmation()).isEqualTo(saisie);
        assertThat(relue.confirmation().modeDeRealisation()).isEqualTo(visio);
        assertThat(saisie.enClair()).contains(", mode de réalisation " + visio);
    }

    @Test
    @DisplayName("la preuve hors ligne se relit : la signature entière, de la position seulement son constat (ADR-0118)")
    void preuve() {
        OperationDeTerrain operation = operation(NatureDOperation.CONFIRMATION_DE_SERVICE);
        PreuveDeTerrain signee = new PreuveDeTerrain(new PreuveDeTerrain.Signature("Jeanne & fils", "REPRESENTANT",
                "M 1 1 L 2 2"), null);
        SaisieDeConfirmation avecSignature = new SaisieDeConfirmation(UUID.randomUUID(), null, null, null, null, null,
                signee);
        assertThat(SaisieRejouable.decoder(operation, SaisieRejouable.encoder(new CommandeDeSaisie(operation,
                avecSignature, null))).confirmation()).isEqualTo(avecSignature);
        assertThat(avecSignature.enClair()).endsWith("signature de « Jeanne & fils » (REPRESENTANT, tracé manuscrit)");

        for (String raison : java.util.Arrays.asList(null, "PERMISSION_REFUSEE")) {
            SaisieDeConfirmation situee = new SaisieDeConfirmation(UUID.randomUUID(), null, null, null, null, null,
                    new PreuveDeTerrain(null, new PreuveDeTerrain.Position(48.45, -68.52, 9.0, raison)));
            String forme = SaisieRejouable.encoder(new CommandeDeSaisie(operation, situee, null));
            assertThat(forme).doesNotContain("48.45", "68.52");
            assertThat(SaisieRejouable.decoder(operation, forme).confirmation().preuve().position())
                    .isEqualTo(new PreuveDeTerrain.Position(null, null, null, raison));
            assertThat(situee.enClair()).doesNotContain("48.45").contains(raison == null ? "relevée" : raison);
        }
        assertThat(new PreuveDeTerrain(new PreuveDeTerrain.Signature("J", "USAGER", null), null).enClair())
                .contains("nom tapé");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new PreuveDeTerrain(null, null))
                .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee.class);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new PreuveDeTerrain(signee.signature(),
                new PreuveDeTerrain.Position(1.0, 1.0, 1.0, null)))
                .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee.class);
    }

    @Test
    @DisplayName("un formulaire se relit tel quel; son contenu en clair est borné (ADR-0118)")
    void formulaire() {
        OperationDeTerrain operation = operation(NatureDOperation.FORMULAIRE);
        SaisieDeFormulaire formulaire = new SaisieDeFormulaire("CHUTES", 2, java.util.Map.of("Q1", "OUI",
                "Q=2&", "a & b = c"));
        CommandeDeSaisie commande = new CommandeDeSaisie(operation, null, null, formulaire);

        assertThat(SaisieRejouable.decoder(operation, SaisieRejouable.encoder(commande)).formulaire())
                .isEqualTo(formulaire);
        assertThat(commande.enClair()).isEqualTo("Formulaire CHUTES (version 2) : Q1 = OUI; Q=2& = a & b = c");
        assertThat(new SaisieDeFormulaire("LONG", 1, java.util.Map.of("Q", "x".repeat(6000))).enClair())
                .hasSize(5000).endsWith("…");
        assertThat(new SaisieDeFormulaire("VIDE", 1, null).reponses()).isEmpty();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new SaisieDeFormulaire(" ", 1, null))
                .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee.class);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new SaisieDeFormulaire("X", 0, null))
                .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee.class);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new CommandeDeSaisie(operation, null, null, null))
                .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee.class);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> SaisieRejouable.decoder(operation, "code=X"))
                .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee.class);
        assertThat(SynchroniserLesSaisies.libelle(commande, "republié")).contains("(formulaire)");
        assertThat(PresentationDeLaReconciliation.enClair(NatureDOperation.FORMULAIRE)).isEqualTo("Formulaire");
    }

    @Test
    @DisplayName("ADR-0143 : les valeurs du dossier reprises se relisent avec leur date; la réconciliation les écarte")
    void formulairePrerempli() {
        OperationDeTerrain operation = operation(NatureDOperation.FORMULAIRE);
        SaisieDeFormulaire formulaire = new SaisieDeFormulaire("IDENTITE", 1, java.util.Map.of("NOM", "Jeanne Lavoie"),
                java.util.Map.of("NOM", new SaisieDeFormulaire.ValeurEmportee("Jeanne Lavoie", SAISIE),
                        "TEL", new SaisieDeFormulaire.ValeurEmportee("", SAISIE.minusSeconds(60))));
        CommandeDeSaisie commande = new CommandeDeSaisie(operation, null, null, formulaire);

        assertThat(SaisieRejouable.decoder(operation, SaisieRejouable.encoder(commande)).formulaire())
                .isEqualTo(formulaire);
        assertThat(commande.enClair()).as("le clair ne cite que les réponses")
                .isEqualTo("Formulaire IDENTITE (version 1) : NOM = Jeanne Lavoie");
        assertThat(formulaire.sansPreremplissages())
                .isEqualTo(new SaisieDeFormulaire("IDENTITE", 1, java.util.Map.of("NOM", "Jeanne Lavoie")));
        assertThat(new SaisieDeFormulaire("VIDE", 1, null, null).preremplissages()).isEmpty();
        assertThatThrownBy(() -> SaisieRejouable.decoder(operation, "code=X&numeroVersion=1&dossier.NOM=x"))
                .as("une valeur reprise sans sa date ne se relit pas").isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new SaisieDeFormulaire.ValeurEmportee(null, SAISIE))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessage("Une valeur du dossier reprise hors ligne porte sa valeur et l'instant de sa lecture.");
        assertThatThrownBy(() -> new SaisieDeFormulaire.ValeurEmportee("x", null))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("une note se relit telle quelle")
    void note() {
        OperationDeTerrain operation = operation(NatureDOperation.NOTE_D_INTERVENTION);
        SaisieDeNote note = new SaisieDeNote(UUID.randomUUID(), "Bain donné; peau intacte.\nÀ revoir.", 45,
                SAISIE.minusSeconds(600));

        CommandeDeSaisie relue = SaisieRejouable.decoder(operation,
                SaisieRejouable.encoder(new CommandeDeSaisie(operation, null, note)));

        assertThat(relue.note()).isEqualTo(note);
        assertThat(relue.operation()).isEqualTo(operation);
    }

    @Test
    @DisplayName("une forme illisible se refuse : la saisie ne peut alors qu'être écartée")
    void illisible() {
        OperationDeTerrain note = operation(NatureDOperation.NOTE_D_INTERVENTION);
        OperationDeTerrain confirmation = operation(NatureDOperation.CONFIRMATION_DE_SERVICE);

        assertThatThrownBy(() -> SaisieRejouable.decoder(note, "resume=x")).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("écartée");
        assertThatThrownBy(() -> SaisieRejouable.decoder(confirmation, "statut=pas-un-uuid"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> SaisieRejouable.decoder(confirmation, "sans-egal"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> SaisieRejouable.decoder(confirmation, null)).isInstanceOf(RegleMetierViolee.class);
    }
}
