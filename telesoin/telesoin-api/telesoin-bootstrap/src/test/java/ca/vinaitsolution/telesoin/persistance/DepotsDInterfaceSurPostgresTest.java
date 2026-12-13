package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.interfacage.BilanDeFlux;
import ca.vinaitsolution.telesoin.domain.interfacage.ChangementDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotChangementsDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotMessagesDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.DirectionDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.NatureDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Les dépôts du journal d'interface et des changements de situation, sur PostgreSQL (ADR-0063, Liquibase 107). */
@DisplayName("Dépôts d'interface sur PostgreSQL (Liquibase 107)")
class DepotsDInterfaceSurPostgresTest extends SurPostgresReel {

    @Autowired private DepotMessagesDInterface messages;
    @Autowired private DepotChangementsDeSituation changements;

    private static MessageDInterface message(IdentifiantEtablissement ici, String flux, String identifiant,
                                             Optional<Instant> date, Instant recu) {
        return new MessageDInterface(UUID.randomUUID(), ici, flux, DirectionDeMessage.ENTRANT,
                new MessageDInterface.Provenance("DCI", "ADT^A01", identifiant, "2.5", date), recu, "e".repeat(64),
                List.of(MessageDInterface.Traitement.traite("Fait.", "systeme", recu)));
    }

    @Test
    @DisplayName("une provenance se consigne une fois; la recherche filtre par flux; un bilan sans date n'a pas de délai")
    void journal() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        ContexteAutorisation contexte = ContexteAutorisation.systeme(ici);
        Instant maintenant = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        assertThat(messages.consigner(message(ici, "adt-a", "M1", Optional.empty(), maintenant), new byte[] {1}))
                .isTrue();
        assertThat(messages.consigner(message(ici, "adt-a", "M1", Optional.empty(), maintenant), new byte[] {2}))
                .isFalse();
        assertThat(messages.consigner(message(ici, "adt-b", "M2", Optional.of(maintenant.minusSeconds(3)),
                maintenant), new byte[] {3})).isTrue();
        assertThat(messages.rechercher(contexte, new DepotMessagesDInterface.Recherche(Optional.of("adt-b"),
                Optional.of(StatutDeMessage.TRAITE), maintenant.minusSeconds(60), maintenant.plusSeconds(60), 10)))
                .extracting(lu -> lu.provenance().identifiantDeMessage()).containsExactly("M2");
        List<BilanDeFlux> bilan = messages.bilan(contexte, maintenant.minusSeconds(60), maintenant.plusSeconds(60));
        assertThat(bilan).extracting(BilanDeFlux::flux).containsExactly("adt-a", "adt-b");
        assertThat(bilan.get(0).delaiMoyenMs()).isEmpty();
        assertThat(bilan.get(1).delaiMaximalMs()).contains(3000L);
        assertThat(messages.rechercher(ContexteAutorisation.systeme(nouvelEtablissement()),
                new DepotMessagesDInterface.Recherche(Optional.empty(), Optional.empty(), maintenant.minusSeconds(60),
                        maintenant.plusSeconds(60), 10))).isEmpty();
    }

    @Test
    @DisplayName("un changement décidé se relit avec sa décision; les décidés suivent les changements à décider")
    void changements() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        ContexteAutorisation contexte = ContexteAutorisation.systeme(ici);
        Instant maintenant = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        MessageDInterface source = message(ici, "adt-a", "M9", Optional.empty(), maintenant);
        messages.consigner(source, new byte[] {1});
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        ChangementDeSituation decide = nouveau(ici, usager, source, maintenant);
        ChangementDeSituation aDecider = nouveau(ici, usager, source, maintenant.plusSeconds(1));
        changements.signaler(decide);
        changements.signaler(aDecider);
        changements.decider(decide.decider(new ChangementDeSituation.Decision(ChangementDeSituation.Issue.ECARTE,
                Optional.empty(), "Erreur de la source", "pil.essai", maintenant)));
        assertThat(changements.recents(contexte, false, 10)).extracting(ChangementDeSituation::identifiant)
                .containsExactly(aDecider.identifiant(), decide.identifiant());
        ChangementDeSituation relu = changements.parIdentifiant(contexte, decide.identifiant()).orElseThrow();
        assertThat(relu.decision().orElseThrow().motif()).isEqualTo("Erreur de la source");
        assertThat(relu.decision().orElseThrow().suspension()).isEmpty();
        assertThat(changements.recents(contexte, true, 10)).extracting(ChangementDeSituation::identifiant)
                .containsExactly(aDecider.identifiant());
    }

    @Test
    @DisplayName("un changement annulé par sa source redevient à décider, garde sa décision, jusqu'à la prise en acte")
    void annulation() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        ContexteAutorisation contexte = ContexteAutorisation.systeme(ici);
        Instant maintenant = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        MessageDInterface source = message(ici, "adt-a", "M1", Optional.empty(), maintenant);
        messages.consigner(source, new byte[] {1});
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        ChangementDeSituation signale = new ChangementDeSituation(UUID.randomUUID(), ici, usager,
                NatureDeSituation.HOSPITALISATION, maintenant, new ChangementDeSituation.Signalement(
                source.identifiant(), "DCI", maintenant, "A01", "V-1"), Optional.empty());
        changements.signaler(signale);
        ChangementDeSituation decide = signale.decider(new ChangementDeSituation.Decision(
                ChangementDeSituation.Issue.ECARTE, Optional.empty(), "Connu", "pil.essai", maintenant));
        changements.decider(decide);
        assertThat(changements.recents(contexte, true, 10)).isEmpty();
        assertThat(changements.annulables(contexte, usager, "DCI", "A03")).isEmpty();
        assertThat(changements.annulables(contexte, usager, "AUTRE", "A01")).isEmpty();
        ChangementDeSituation annulable = changements.annulables(contexte, usager, "DCI", "A01").getFirst();
        assertThat(annulable).isEqualTo(decide);
        ChangementDeSituation annule = annulable.annuler(source.identifiant(), "DCI", maintenant);
        changements.annuler(annule);
        assertThat(changements.annulables(contexte, usager, "DCI", "A01")).isEmpty();
        assertThat(changements.recents(contexte, true, 10)).containsExactly(annule);
        ChangementDeSituation pris = annule.prendreActe(new ChangementDeSituation.PriseEnActe("Vu", "pil.essai",
                maintenant));
        changements.prendreActe(pris);
        assertThat(changements.recents(contexte, true, 10)).isEmpty();
        assertThat(changements.parIdentifiant(contexte, pris.identifiant())).contains(pris);
        // Sous JPA (US-609-h9), le refus d'unicité remonte en DataIntegrityViolationException, parente de
        // DuplicateKeyException : même réponse 409, aucun appelant ne distingue la sous-classe.
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> changements.annuler(annule))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    private static ChangementDeSituation nouveau(IdentifiantEtablissement ici, IdentifiantUsager usager,
                                                 MessageDInterface source, Instant le) {
        return new ChangementDeSituation(UUID.randomUUID(), ici, usager, NatureDeSituation.HOSPITALISATION, le,
                new ChangementDeSituation.Signalement(source.identifiant(), "DCI", le), Optional.empty());
    }
}
