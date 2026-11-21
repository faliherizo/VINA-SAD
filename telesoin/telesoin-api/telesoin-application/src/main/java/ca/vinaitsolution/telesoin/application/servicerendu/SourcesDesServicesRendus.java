package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.servicerendu.AutorisationsDesServices;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.MandatsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencesPrevues;
import ca.vinaitsolution.telesoin.domain.servicerendu.PremieresInterventions;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Ce que lisent et écrivent les cas d'utilisation des services rendus (ADR-0043), regroupé pour garder des
 * signatures courtes. Le calendrier de l'établissement — instant, jour civil, fuseau — et la source des
 * identifiants sont injectés pour que les essais soient déterministes.
 *
 * @param ailleurs ce que le suivi lit ou signale aux autres modules, toujours par un port
 * @param regles   les règles de chaque établissement (paramètres du module)
 */
public record SourcesDesServicesRendus(DepotServicesRendus services, Ailleurs ailleurs,
                                       ConsulterLesReferentiels referentiels, CalendrierDesEtablissements calendrier,
                                       Supplier<UUID> identifiants,
                                       Function<IdentifiantEtablissement, ReglesDesServicesRendus> regles) {

    /**
     * Les autres modules : la planification (occurrences prévues), les demandes et les plans (service
     * autorisé, première intervention), la structure (équipes), le registre des usagers (leur nom) et les
     * mandats confiés aux partenaires (ADR-0047).
     */
    public record Ailleurs(OccurrencesPrevues occurrences, AutorisationsDesServices autorisations,
                           PremieresInterventions premieresInterventions, DepotOrganisation organisation,
                           DepotUsagers usagers, MandatsDesPartenaires mandats) {
    }
}
