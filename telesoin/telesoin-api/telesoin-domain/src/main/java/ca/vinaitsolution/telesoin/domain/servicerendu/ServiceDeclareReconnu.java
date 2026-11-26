package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Un service qu'un partenaire a déclaré sur son mandat et que l'équipe a reconnu (critère 8.5, ADR-0081, ADR-0135),
 * tel que le suivi des services rendus le lit : il devient le service rendu de l'occurrence planifiée qu'il concerne,
 * si l'établissement le règle.
 *
 * <p>L'occurrence concernée est la première du jour déclaré, dans le fuseau de l'établissement, qui soit active, du
 * même usager, issue de la demande que couvre le mandat (à son début prévu), avec un lieu, sans service rendu, et dont
 * la fin — début prévu plus la durée déclarée — est passée. Aucune ne l'est : le service reste une déclaration.
 *
 * @param declaration l'identifiant de la déclaration, cité par la provenance du service rendu
 * @param par         la personne de l'équipe qui l'a reconnu, signataire de la saisie
 * @param le          l'instant de la reconnaissance
 */
public record ServiceDeclareReconnu(UUID declaration, IdentifiantUsager usager, MandatsDesPartenaires.MandatConfie mandat,
                                    LocalDate jour, Duration duree, String par, Instant le) {

    /** Ce que cite la provenance de la saisie : la déclaration d'où vient le service rendu. */
    public static final String PROVENANCE = "Service déclaré par le partenaire et reconnu par l'équipe : ";

    public ServiceDeclareReconnu {
        if (declaration == null || usager == null || mandat == null || jour == null || duree == null || le == null
                || par == null || par.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.service-declare-reconnu-complet",
                    "Un service déclaré reconnu nomme sa déclaration, l'usager, le mandat, le jour, la durée, "
                    + "qui l'a reconnu et quand.");
        }
    }

    /** L'occurrence que ce service concerne, parmi celles de l'équipe du mandat; {@code rendues} en ont déjà un. */
    public Optional<OccurrencePrevue> occurrenceConcernee(List<OccurrencePrevue> prevues, Collection<UUID> rendues,
                                                          Instant maintenant) {
        return prevues.stream()
                .filter(prevue -> !prevue.annulee() && prevue.jour().equals(jour))
                .filter(prevue -> prevue.usager().filter(usager::equals).isPresent())
                .filter(prevue -> prevue.lieu() != null && !prevue.lieu().isBlank())
                .filter(mandat::couvre)
                .filter(prevue -> !rendues.contains(prevue.identifiant()))
                .filter(prevue -> !prevue.periode().debut().plus(duree).isAfter(maintenant))
                .min(Comparator.comparing((OccurrencePrevue prevue) -> prevue.periode().debut()));
    }

    /**
     * Le service rendu de cette occurrence : réalisé, du début prévu pendant la durée déclarée, au lieu prévu, saisi a
     * posteriori par la personne qui a reconnu la déclaration, qu'il cite en provenance.
     */
    public ServiceRendu serviceRendu(UUID identifiant, UUID version, OccurrencePrevue prevue, Statut realise) {
        if (realise.nature() != NatureDeRealisation.REALISE) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.service-declare-reconnu-realise",
                    "Un service déclaré reconnu devient un service réalisé.");
        }
        Instant debut = prevue.periode().debut();
        ConstatDuService constat = new ConstatDuService(realise, prevue.service(),
                Optional.of(new Realisation(new Intervalle(debut, debut.plus(duree)), duree, prevue.lieu(), Set.of())),
                Optional.empty());
        Signature signature = new Signature(par, le, ModeDeConfirmation.SAISIE_ADMINISTRATIVE,
                Optional.of(PROVENANCE + declaration));
        return ServiceRendu.confirmer(new ServiceRendu.Entete(identifiant, prevue.etablissement(), prevue.identifiant(),
                prevue.intervention(), prevue.equipe(), prevue.usager()),
                new VersionDuServiceRendu(version, 1, constat, signature, Optional.empty()));
    }
}
