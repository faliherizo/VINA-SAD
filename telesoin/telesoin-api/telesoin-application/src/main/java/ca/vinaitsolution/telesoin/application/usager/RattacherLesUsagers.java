package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Rattachement des usagers à leur territoire de résidence et à leurs programmes (critères 1.3, 5.10
 * et 12.1 du Devis).
 *
 * <p>Un territoire ou un programme choisi de neuf doit être actif; ce que l'usager porte déjà le
 * reste, même désactivé depuis — sans quoi corriger ses programmes obligerait à le déplacer d'un
 * territoire fermé. Le rattachement ne touche pas au dossier clinique : il répartit la charge, et
 * n'ouvre ni ne ferme l'accès que si l'établissement a limité le dossier au territoire (QR-06,
 * ADR-0197 : {@link BorneTerritorialeParReglage}).
 */
public class RattacherLesUsagers {

    private final DepotUsagers usagers;
    private final DepotRattachementsDesUsagers rattachements;
    private final DepotOrganisation organisation;
    private final ConsulterLesReferentiels referentiels;

    public RattacherLesUsagers(DepotUsagers usagers, DepotRattachementsDesUsagers rattachements,
                               DepotOrganisation organisation, ConsulterLesReferentiels referentiels) {
        this.usagers = usagers;
        this.rattachements = rattachements;
        this.organisation = organisation;
        this.referentiels = referentiels;
    }

    /** Territoire (code, vide pour aucun) et programmes (identifiants de valeurs) retenus. */
    public record CommandeRattachement(String territoire, Set<UUID> programmes) {
    }

    /** Le territoire retenu, lisible même désactivé. */
    public record VueTerritoire(String code, String libelle, boolean actif) {
    }

    public record VueRattachement(String usager, String nomAffichage, VueTerritoire territoire,
                                  List<VueChoix> programmes) {
    }

    /** Une page du registre, chaque usager avec son rattachement — ou sans, s'il n'en a pas. */
    @Journalise(ActeJournalise.CONSULTER_LE_REGISTRE_DES_USAGERS)
    public Page<VueRattachement> rechercher(ContexteAutorisation contexte, String terme, Pagination pagination) {
        exigerLaGestion(contexte);
        Page<Usager> page = usagers.rechercher(contexte, terme, pagination);
        Map<IdentifiantUsager, RattachementDeLUsager> parUsager = rattachements.deCes(contexte,
                page.elements().stream().map(Usager::identifiant).toList()).stream()
                .collect(Collectors.toMap(RattachementDeLUsager::usager, Function.identity()));
        Map<String, Territoire> territoires = organisation.territoires(contexte).stream()
                .collect(Collectors.toMap(Territoire::code, Function.identity()));
        Function<IdentifiantValeur, ValeurDeReferentiel> programmes = referentiels.resolveur(
                contexte.etablissement(), ReferentielsDeLOrganisation.PROGRAMME);
        return page.transformer(usager -> vue(usager, Optional.ofNullable(parUsager.get(usager.identifiant()))
                .orElseGet(() -> RattachementDeLUsager.aucun(usager.identifiant(), usager.etablissement())),
                territoires, programmes));
    }

    @Journalise(ActeJournalise.RATTACHER_UN_USAGER)
    public void rattacher(ContexteAutorisation contexte, IdentifiantUsager usager, CommandeRattachement commande) {
        exigerLaGestion(contexte);
        usagers.parIdentifiant(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.usager.aucune-fiche-usager",
                        "Aucune fiche pour cet usager."));
        RattachementDeLUsager precedent = rattachements.deCes(contexte, List.of(usager)).stream().findFirst()
                .orElseGet(() -> RattachementDeLUsager.aucun(usager, contexte.etablissement()));
        Set<IdentifiantValeur> programmes = commande.programmes() == null ? Set.of()
                : commande.programmes().stream().map(IdentifiantValeur::new).collect(Collectors.toSet());
        RattachementDeLUsager nouveau = precedent.rattache(Optional.ofNullable(commande.territoire()), programmes);
        nouveau.territoireChoisiDepuis(precedent).ifPresent(code -> exigerUnTerritoireActif(contexte, code));
        nouveau.programmesAjoutesDepuis(precedent).forEach(programme -> referentiels.exigerActive(
                contexte.etablissement(), ReferentielsDeLOrganisation.PROGRAMME, programme.valeur()));
        rattachements.enregistrer(nouveau);
    }

    private void exigerUnTerritoireActif(ContexteAutorisation contexte, String code) {
        Territoire territoire = organisation.territoire(contexte, code)
                .orElseThrow(() -> new RegleMetierViolee("refus.application.usager.territoire-existe",
                        "Le territoire « {{code}} » n'existe pas.",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
        if (!territoire.actif()) {
            throw new RegleMetierViolee("refus.application.usager.territoire-desactive-recoit-plus-nouveaux-usagers",
                    "Le territoire « {{territoire}} » est désactivé : il ne reçoit plus de nouveaux usagers.",
                    ParametreDeRefus.texte("territoire", String.valueOf(territoire.libelle())));
        }
    }

    private static VueRattachement vue(Usager usager, RattachementDeLUsager rattachement,
                                       Map<String, Territoire> territoires,
                                       Function<IdentifiantValeur, ValeurDeReferentiel> programmes) {
        VueTerritoire territoire = rattachement.territoire().map(territoires::get)
                .map(trouve -> new VueTerritoire(trouve.code(), trouve.libelle(), trouve.actif())).orElse(null);
        return new VueRattachement(usager.identifiant().toString(), usager.nomAffichage(), territoire,
                rattachement.programmes().stream().map(programmes).map(VueChoix::de)
                        .sorted(Comparator.comparing(VueChoix::libelle)).toList());
    }

    private static void exigerLaGestion(ContexteAutorisation contexte) {
        contexte.exigerPermission("usager.rattachements.gerer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
    }
}
