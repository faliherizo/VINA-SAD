package ca.vinaitsolution.telesoin.application.tournee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.AttestationDeSignatureHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.DepotAttestationsDeSignatureHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.SignatureHorsLigne;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link DepotAttestationsDeSignatureHorsLigne} (ADR-0171), exécuté contre chaque implémentation — en
 * mémoire et JDBC sur PostgreSQL — pour qu'elles se substituent l'une à l'autre (LSP) : l'attestation se relit à
 * l'identique, instants compris à la milliseconde; une note n'en a qu'une; un établissement ne lit pas celles d'un
 * autre.
 */
public abstract class ContratDuDepotDesAttestationsHorsLigne {

    /** Instants à la milliseconde : c'est la précision de l'horloge de l'appareil, et celle que la base garde. */
    private static final Instant SIGNEE_A = Instant.parse("2027-03-01T14:30:12.345Z");
    private static final Instant RECUE_A = Instant.parse("2027-03-01T15:00:00.678Z");

    /** Le dépôt essayé. */
    protected abstract DepotAttestationsDeSignatureHorsLigne depot();

    /** Un établissement neuf, où le dépôt n'a encore rien. */
    protected abstract IdentifiantEtablissement etablissement();

    private static AttestationDeSignatureHorsLigne attestation(IdentifiantEtablissement etablissement, UUID note) {
        return new AttestationDeSignatureHorsLigne(UUID.randomUUID(), etablissement,
                new IdentifiantUsager(UUID.randomUUID()), note, UUID.randomUUID(),
                SignatureHorsLigne.de("inf.terrain", SIGNEE_A, "ab".repeat(32)), RECUE_A);
    }

    @Test
    @DisplayName("contrat — l'attestation conservée se relit à l'identique par sa note")
    void relue() {
        IdentifiantEtablissement ici = etablissement();
        AttestationDeSignatureHorsLigne attestation = attestation(ici, UUID.randomUUID());

        depot().conserver(attestation);

        assertThat(depot().deLaNote(ici, attestation.note())).contains(attestation);
    }

    @Test
    @DisplayName("contrat — une note sans attestation n'en a pas")
    void absente() {
        assertThat(depot().deLaNote(etablissement(), UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("contrat — une note n'a qu'une attestation : la seconde est refusée, la première reste")
    void uneParNote() {
        IdentifiantEtablissement ici = etablissement();
        UUID note = UUID.randomUUID();
        AttestationDeSignatureHorsLigne premiere = attestation(ici, note);
        depot().conserver(premiere);

        assertThatThrownBy(() -> depot().conserver(attestation(ici, note))).isInstanceOf(RegleMetierViolee.class);
        assertThat(depot().deLaNote(ici, note)).contains(premiere);
    }

    @Test
    @DisplayName("contrat — un établissement ne lit pas l'attestation d'un autre")
    void cloisonnee() {
        IdentifiantEtablissement ici = etablissement();
        AttestationDeSignatureHorsLigne attestation = attestation(ici, UUID.randomUUID());
        depot().conserver(attestation);

        assertThat(depot().deLaNote(etablissement(), attestation.note())).isEmpty();
    }
}
