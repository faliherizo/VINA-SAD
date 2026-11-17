package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.CompteurDeLicences;
import ca.vinaitsolution.telesoin.domain.tenant.ContratDeLicence;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContrats;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Contrats et décompte de licences en mémoire (DYN-SA-08), fidèles aux ports. */
public final class ContratsEnMemoire implements DepotContrats, CompteurDeLicences {

    private final Map<String, ContratDeLicence> contrats = new HashMap<>();
    private final Map<String, Long> consommees = new HashMap<>();

    public ContratsEnMemoire consommant(IdentifiantEtablissement etablissement, long nombre) {
        consommees.put(etablissement.code(), nombre);
        return this;
    }

    @Override
    public Optional<ContratDeLicence> de(IdentifiantEtablissement etablissement) {
        return Optional.ofNullable(contrats.get(etablissement.code()));
    }

    @Override
    public void enregistrer(ContratDeLicence contrat) {
        contrats.put(contrat.etablissement().code(), contrat);
    }

    @Override
    public long consommees(IdentifiantEtablissement etablissement) {
        return consommees.getOrDefault(etablissement.code(), 0L);
    }
}
