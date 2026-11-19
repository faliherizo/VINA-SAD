package ca.vinaitsolution.telesoin.application.horaire;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.horaire.DepotAbsences;
import ca.vinaitsolution.telesoin.domain.horaire.DepotExceptionsDHoraire;
import ca.vinaitsolution.telesoin.domain.horaire.DepotHorairesTypes;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Ce que lisent les cas d'utilisation des horaires (ADR-0033), regroupé pour garder des signatures
 * courtes : versions d'horaire, exceptions, absences, la structure (équipes, territoires, ports
 * d'attache), les référentiels — puis le calendrier de l'établissement, qui donne à la fois l'instant, le
 * jour civil et le fuseau, et la source des identifiants, injectés pour que les essais soient
 * déterministes.
 */
public record SourcesDesHoraires(DepotHorairesTypes horaires, DepotExceptionsDHoraire exceptions,
                                 DepotAbsences absences, DepotOrganisation organisation, DepotPortsDAttache ports,
                                 ConsulterLesReferentiels referentiels, CalendrierDesEtablissements calendrier,
                                 Supplier<UUID> identifiants) {
}
