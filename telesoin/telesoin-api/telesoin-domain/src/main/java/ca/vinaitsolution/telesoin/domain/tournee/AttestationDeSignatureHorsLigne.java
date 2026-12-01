package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * La preuve, conservée au dossier, qu'une note d'intervention a été signée hors ligne et reçue intacte (addenda 1,
 * Q24; critères 4.8 et 6.9 du Devis, ADR-0171).
 *
 * <p>Elle ne se crée qu'après la vérification de la note ({@link NoteSigneeHorsLigne#exigerIntegre}) et sa
 * consignation : elle désigne la note écrite au dossier, la saisie de terrain qui l'a portée (identifiant client),
 * la signature telle que l'appareil l'a figée, et l'instant de réception du serveur — le seul instant sûr. Les deux
 * instants se lisent ensemble : la note a été signée au plus tard à la réception, et à l'instant déclaré si
 * l'horloge de l'appareil était juste.
 */
public record AttestationDeSignatureHorsLigne(UUID identifiant, IdentifiantEtablissement etablissement,
                                              IdentifiantUsager usager, UUID note, UUID identifiantClient,
                                              SignatureHorsLigne signature, Instant recueA) {

    public AttestationDeSignatureHorsLigne {
        if (identifiant == null || etablissement == null || usager == null || note == null
                || identifiantClient == null || signature == null || recueA == null) {
            throw new RegleMetierViolee("refus.domaine.tournee.attestation-hors-ligne-incomplete",
                    "L'attestation d'une note signée hors ligne désigne l'établissement, l'usager, la note, la "
                            + "saisie, la signature et l'instant de réception.");
        }
        if (signature.signeeA().isAfter(recueA.plus(OperationDeTerrain.DERIVE_TOLEREE))) {
            throw new RegleMetierViolee("refus.domaine.tournee.signature-datee-dans-l-avenir",
                    "La signature est datée dans l'avenir : vérifiez l'heure de l'appareil.");
        }
    }

    /**
     * Le délai entre la signature déclarée et la réception : nul si l'horloge de l'appareil avançait, dans la
     * dérive tolérée. Il dit combien de temps la note a attendu le réseau, selon l'appareil.
     */
    public Duration delaiDeTransmission() {
        Duration delai = Duration.between(signature.signeeA(), recueA);
        return delai.isNegative() ? Duration.ZERO : delai;
    }
}
