package ca.vinaitsolution.telesoin.application.referentiel;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.application.plateforme.VueChamp;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.SaisieDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * US-202 (DYN-TA-01) — l'administration de l'établissement gère les valeurs des référentiels des
 * modules qui lui sont offerts : ajouter, renommer, réordonner, désactiver, réactiver.
 *
 * <p>Il n'existe pas d'opération de suppression, et c'est la règle (FONC-T04) : une valeur peut être
 * référencée par une note vieille de six ans, qui doit se relire telle qu'elle a été écrite.
 */
public class AdministrerLesReferentiels {

    private static final String LANGUE = "fr";

    private final ChargementDesReferentiels chargement;
    private final GardeDesModules garde;
    private final TraductionDesLibelles traduction;

    public AdministrerLesReferentiels(ChargementDesReferentiels chargement, GardeDesModules garde,
                                      TraductionDesLibelles traduction) {
        this.chargement = chargement;
        this.garde = garde;
        this.traduction = traduction;
    }

    /**
     * Un type, sa forme et le nombre de ses valeurs.
     *
     * @param libelle nom lisible du type (« referentiel.&lt;clé&gt;.libelle »), sa clé à défaut
     */
    public record VueType(String cle, String libelle, String module, String parent,
                          List<VueChamp> attributs, int valeurs, int actives) {
    }

    public List<VueType> types(ContexteAutorisation contexte) {
        exigerAdministration(contexte);
        return chargement.catalogue().types(module -> garde.estActif(contexte, module)).stream()
                .map(type -> versVue(contexte, type))
                .toList();
    }

    public List<VueValeur> valeurs(ContexteAutorisation contexte, String type) {
        return vues(charger(contexte, type));
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_REFERENTIEL)
    public VueValeur ajouter(ContexteAutorisation contexte, String type, SaisieDeValeur saisie) {
        Referentiel referentiel = charger(contexte, type);
        IdentifiantValeur id = new IdentifiantValeur(chargement.nouvelIdentifiant());
        Referentiel complete = referentiel.ajouter(id, saisie, chargement.parents(contexte.etablissement(),
                referentiel.type()));
        chargement.enregistrer(complete);
        return VueValeur.depuis(complete.valeur(id), LANGUE);
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_REFERENTIEL)
    public VueValeur modifier(ContexteAutorisation contexte, String type, UUID id, SaisieDeValeur saisie) {
        return appliquer(contexte, type, id, referentiel -> referentiel.modifier(new IdentifiantValeur(id),
                saisie, chargement.parents(contexte.etablissement(), referentiel.type())));
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_REFERENTIEL)
    public VueValeur desactiver(ContexteAutorisation contexte, String type, UUID id) {
        return appliquer(contexte, type, id, referentiel -> referentiel.desactiver(new IdentifiantValeur(id)));
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_REFERENTIEL)
    public VueValeur reactiver(ContexteAutorisation contexte, String type, UUID id) {
        return appliquer(contexte, type, id, referentiel -> referentiel.reactiver(new IdentifiantValeur(id)));
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_REFERENTIEL)
    public List<VueValeur> deplacer(ContexteAutorisation contexte, String type, UUID id, int rang) {
        Referentiel deplace = charger(contexte, type).deplacer(new IdentifiantValeur(id), rang);
        chargement.enregistrer(deplace);
        return vues(deplace);
    }

    private VueValeur appliquer(ContexteAutorisation contexte, String type, UUID id,
                                UnaryOperator<Referentiel> operation) {
        Referentiel modifie = operation.apply(charger(contexte, type));
        chargement.enregistrer(modifie);
        return VueValeur.depuis(modifie.valeur(new IdentifiantValeur(id)), LANGUE);
    }

    private Referentiel charger(ContexteAutorisation contexte, String type) {
        exigerAdministration(contexte);
        TypeDeReferentiel declare = chargement.catalogue().type(type);
        garde.exigerActif(contexte, declare.module());
        return chargement.charger(contexte.etablissement(), type);
    }

    private VueType versVue(ContexteAutorisation contexte, TypeDeReferentiel type) {
        Referentiel referentiel = chargement.charger(contexte.etablissement(), type.cle());
        return new VueType(type.cle(),
                traduction.traduire("referentiel." + type.cle() + ".libelle").orElse(type.cle()),
                type.module().valeur(), type.typeParent(),
                VueChamp.de(type.attributs(),
                        cle -> traduction.traduire("attribut." + cle + ".libelle").orElse(cle)),
                referentiel.valeurs().size(),
                referentiel.proposees(java.util.Optional.empty()).size());
    }

    private static List<VueValeur> vues(Referentiel referentiel) {
        return referentiel.valeurs().stream().map(valeur -> VueValeur.depuis(valeur, LANGUE)).toList();
    }

    private static void exigerAdministration(ContexteAutorisation contexte) {
        contexte.exigerPermission("referentiel.referentiels.administrer", Role.ROLE_TS_ADMINISTRATION);
    }
}
