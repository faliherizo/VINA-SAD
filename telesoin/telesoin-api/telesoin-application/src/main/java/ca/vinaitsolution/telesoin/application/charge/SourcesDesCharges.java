package ca.vinaitsolution.telesoin.application.charge;

import ca.vinaitsolution.telesoin.application.organisation.ParametresDesLieux;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.charge.ActivitesDeTravail;
import ca.vinaitsolution.telesoin.domain.charge.DepotAttributionsDeCas;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Ce que lisent et écrivent les cas d'utilisation des charges (ADR-0045), regroupé pour garder des signatures
 * courtes. Le calendrier de l'établissement et la source des identifiants sont injectés pour que les essais
 * soient déterministes.
 *
 * @param activites  la planification et les services rendus, lus par un port
 * @param ailleurs   les autres modules, toujours par leurs ports
 * @param parametres la charge de cas cible, résolue au port d'attache de chaque intervenant (ADR-0024)
 */
public record SourcesDesCharges(DepotAttributionsDeCas attributions, ActivitesDeTravail activites, Ailleurs ailleurs,
                                ConsulterLesReferentiels referentiels, ParametresDesLieux parametres,
                                CalendrierDesEtablissements calendrier, Supplier<UUID> identifiants) {

    /** La structure (équipes, unités, ports d'attache) et le registre des usagers (nom, rattachements). */
    public record Ailleurs(DepotOrganisation organisation, DepotPortsDAttache ports, DepotUsagers usagers,
                           DepotRattachementsDesUsagers rattachements) {
    }
}
