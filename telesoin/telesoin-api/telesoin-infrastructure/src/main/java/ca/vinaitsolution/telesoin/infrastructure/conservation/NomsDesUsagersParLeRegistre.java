package ca.vinaitsolution.telesoin.infrastructure.conservation;

import ca.vinaitsolution.telesoin.domain.conservation.NomsDesUsagers;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Le nom présenté des usagers archivés, lu au registre des usagers en une interrogation (ADR-0092). */
public class NomsDesUsagersParLeRegistre implements NomsDesUsagers {

    private final DepotUsagers usagers;

    public NomsDesUsagersParLeRegistre(DepotUsagers usagers) {
        this.usagers = usagers;
    }

    @Override
    public Map<UUID, String> noms(ContexteAutorisation contexte, Collection<UUID> visees) {
        // Un dossier ne s'archive qu'une fois (uq_element_archive_usager) : un usager, une fiche.
        return usagers.parIdentifiants(contexte, visees.stream().map(IdentifiantUsager::new).toList()).stream()
                .collect(Collectors.toMap(usager -> usager.identifiant().valeur(), Usager::nomAffichage));
    }
}
