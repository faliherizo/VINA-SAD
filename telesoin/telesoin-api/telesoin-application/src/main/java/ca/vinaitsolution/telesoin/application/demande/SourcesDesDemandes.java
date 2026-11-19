package ca.vinaitsolution.telesoin.application.demande;

import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVie;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.demande.DepotDemandes;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Ce que lisent les cas d'utilisation des demandes (ADR-0029), regroupé pour garder des signatures
 * courtes : les demandes, le registre des usagers, la structure (équipes, territoires), les référentiels
 * et les cycles de vie — puis l'horloge de l'établissement et la source des identifiants, injectées
 * pour que les essais soient déterministes.
 */
public record SourcesDesDemandes(DepotDemandes demandes, DepotUsagers usagers, DepotOrganisation organisation,
                                 ConsulterLesReferentiels referentiels, CyclesDeVie cycles,
                                 CalendrierDesEtablissements calendrier, Supplier<UUID> identifiants) {
}
