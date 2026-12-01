package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.signature.Intervenant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Les équipes auxquelles une étape du circuit de signature peut être confiée (addenda 1 Q25, ADR-0173), lues par le
 * port de la structure organisationnelle, jamais par ses tables : celles dont une personne est membre au moment de
 * l'acte, et toutes les équipes actives de l'établissement, que la matrice peut nommer.
 */
public class EquipesDesSignataires {

    private final DepotOrganisation organisation;

    public EquipesDesSignataires(DepotOrganisation organisation) {
        this.organisation = organisation;
    }

    /** Les équipes actives dont la personne du contexte est membre maintenant. */
    public List<Intervenant.Equipe> de(ContexteAutorisation contexte) {
        return organisation.equipesDe(contexte, contexte.identifiantUtilisateur()).stream()
                .filter(Equipe::estActive).map(EquipesDesSignataires::equipe).toList();
    }

    /** Les équipes actives de l'établissement, de tous ses territoires et points de service, par libellé. */
    public List<Intervenant.Equipe> actives(ContexteAutorisation contexte) {
        return organisation.territoires(contexte).stream()
                .map(Territoire::code)
                .flatMap(territoire -> organisation.pointsDeService(contexte, territoire).stream())
                .map(PointDeService::code)
                .flatMap(point -> organisation.equipes(contexte, point).stream())
                .filter(Equipe::estActive)
                .map(EquipesDesSignataires::equipe)
                .sorted(Comparator.comparing(Intervenant.Equipe::libelle))
                .toList();
    }

    /** Toutes les équipes nommées par ces identifiants, actives ou non : une équipe désactivée garde son libellé. */
    public List<Intervenant.Equipe> nommees(ContexteAutorisation contexte, Stream<String> identifiants) {
        return identifiants.distinct()
                .flatMap(identifiant -> organisation.equipe(contexte,
                        new IdentifiantEquipe(UUID.fromString(identifiant))).stream())
                .map(EquipesDesSignataires::equipe)
                .toList();
    }

    private static Intervenant.Equipe equipe(Equipe equipe) {
        return new Intervenant.Equipe(equipe.identifiant().valeur().toString(), equipe.libelle());
    }
}
