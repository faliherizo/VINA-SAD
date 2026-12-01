package ca.vinaitsolution.telesoin.application.espaceusager;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Ce à quoi un proche aidant ou le personnel d'un milieu de vie a accès.
 *
 * <p>Jusqu'ici, ces deux profils pouvaient consulter un dossier <em>à condition de connaître son
 * adresse</em>. C'est un accès réel mais inutilisable : un proche aidant ne retient pas un
 * identifiant de trente-six caractères, et une préposée en résidence en suit plusieurs.
 *
 * <p>Ce cas d'utilisation répond à la seule question que ces profils se posent en ouvrant
 * l'application : <strong>de qui suis-je responsable, et que puis-je faire pour chacun ?</strong>
 *
 * <p>La liste est <strong>dérivée des consentements en vigueur</strong>, jamais d'une appartenance
 * conservée ailleurs. Une révocation produit donc un effet immédiat : la personne disparaît de la
 * liste au rafraîchissement suivant, sans attendre l'expiration d'une session.
 */
public class ConsulterMesAcces {

    private final DepotConsentements depotConsentements;
    private final DepotEpisodesSuivi depotEpisodes;
    private final ConsulterLesReferentiels referentiels;
    private final Clock horloge;

    public ConsulterMesAcces(DepotConsentements depotConsentements, DepotEpisodesSuivi depotEpisodes,
                             ConsulterLesReferentiels referentiels, Clock horloge) {
        this.depotConsentements = depotConsentements;
        this.depotEpisodes = depotEpisodes;
        this.referentiels = referentiels;
        this.horloge = horloge;
    }

    /**
     * Une personne suivie, telle qu'un tiers consenti la voit.
     *
     * @param peutSaisir le consentement autorise-t-il à transmettre une mesure pour elle
     * @param recoitDesNotifications le consentement autorise-t-il à être prévenu
     * @param suiviOuvert le suivi est-il encore actif — un consentement survit à la fin du suivi
     * @param typeDeLien identifiant de la valeur du référentiel « type-de-beneficiaire »
     */
    public record UsagerAccessible(String usager, String etablissement, String typeDeLien,
                                   String libelleLien, boolean peutSaisir,
                                   boolean recoitDesNotifications, boolean suiviOuvert,
                                   String codeProtocole, Instant consentementDepuis) {
    }

    public List<UsagerAccessible> executer(ContexteAutorisation contexte) {
        if (!contexte.possedeUnDes(Role.ROLE_TS_PROCHE, Role.ROLE_TS_MILIEU_VIE)) {
            throw new AccesRefuse("refus.application.espaceusager.espace-celui-proches-aidants-personnel-milieux-vie",
                    "Cet espace est celui des proches aidants et du personnel des milieux de vie. "
                            + "Les intervenants disposent de la cohorte, qui leur en dit davantage.");
        }

        Instant maintenant = horloge.instant();
        // Seuls les consentements de l'établissement de la session sont listés : un seul référentiel.
        Function<IdentifiantValeur, ValeurDeReferentiel> types = referentiels.resolveur(contexte.etablissement(),
                Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE);

        return depotConsentements.dontBeneficie(contexte.identifiantUtilisateur()).stream()
                // Un consentement révoqué n'ouvre plus rien : il reste au dossier pour la
                // traçabilité, mais il n'a pas à figurer dans une liste d'accès courants.
                .filter(consentement -> consentement.autoriseLaConsultationA(maintenant))
                .filter(consentement ->
                        consentement.etablissement().equals(contexte.etablissement()))
                .map(consentement -> versVue(contexte, consentement, types.apply(consentement.typeBeneficiaire()),
                        maintenant))
                .sorted(Comparator.comparing(UsagerAccessible::usager))
                .toList();
    }

    private UsagerAccessible versVue(ContexteAutorisation contexte, Consentement consentement,
                                     ValeurDeReferentiel type, Instant maintenant) {
        // Le protocole n'est lisible que si le suivi est ouvert ; un consentement survit à la
        // clôture, et afficher un protocole terminé laisserait croire à un suivi en cours.
        var episode = depotEpisodes.episodeOuvertDe(contexte, consentement.usager());

        return new UsagerAccessible(
                consentement.usager().toString(),
                consentement.etablissement().code(),
                type.id().valeur().toString(),
                type.libelles().francais(),
                consentement.autoriseLaSaisieA(maintenant),
                consentement.autoriseLesNotificationsA(maintenant),
                episode.isPresent(),
                episode.flatMap(suivi -> suivi.protocole()).map(protocole -> protocole.code()).orElse(null),
                consentement.accordeA());
    }
}
