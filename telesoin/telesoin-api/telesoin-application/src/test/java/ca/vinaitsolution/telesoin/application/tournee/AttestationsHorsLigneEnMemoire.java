package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.AttestationDeSignatureHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.DepotAttestationsDeSignatureHorsLigne;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Double en mémoire du dépôt des attestations hors ligne (ADR-0171), tenu au même contrat que l'adaptateur JDBC. */
final class AttestationsHorsLigneEnMemoire implements DepotAttestationsDeSignatureHorsLigne {

    private final Map<String, AttestationDeSignatureHorsLigne> attestations = new HashMap<>();

    @Override
    public void conserver(AttestationDeSignatureHorsLigne attestation) {
        if (attestations.putIfAbsent(cle(attestation.etablissement(), attestation.note()), attestation) != null) {
            throw new RegleMetierViolee("Cette note porte déjà l'attestation de sa signature hors ligne.");
        }
    }

    @Override
    public Optional<AttestationDeSignatureHorsLigne> deLaNote(IdentifiantEtablissement etablissement, UUID note) {
        return Optional.ofNullable(attestations.get(cle(etablissement, note)));
    }

    boolean estVide() {
        return attestations.isEmpty();
    }

    int taille() {
        return attestations.size();
    }

    private static String cle(IdentifiantEtablissement etablissement, UUID note) {
        return etablissement.code() + "/" + note;
    }
}
