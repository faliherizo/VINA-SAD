package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Port de lecture : le nom présenté de ces usagers, pour la liste des dossiers archivés (ADR-0092). Un usager sans
 * fiche lisible est simplement absent du résultat.
 */
public interface NomsDesUsagers {

    Map<UUID, String> noms(ContexteAutorisation contexte, Collection<UUID> usagers);
}
