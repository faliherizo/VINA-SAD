package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.signature.SourceDeDocuments;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import ca.vinaitsolution.telesoin.domain.signature.Declinaison;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.FormeCanonique;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Les versions de plan d'intervention, comme documents signables (critères 4.2 et 4.8, ADR-0030, ADR-0041).
 *
 * <p>Une version, non un plan : c'est la version qui est arrêtée, en ajout seul, et qu'une infirmière
 * signe. Réviser le plan ajoute une version, qui se signe à son tour; la version signée ne change pas.
 * L'identifiant d'une version est celui du plan suivi de {@code -v} et de son numéro.
 */
public class VersionsDePlanSignables implements SourceDeDocuments {

    public static final TypeDeDocument TYPE = new TypeDeDocument("version-de-plan");

    private static final Pattern IDENTIFIANT = Pattern.compile(
            "([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})-v([1-9][0-9]{0,4})");

    private final DepotPlansDIntervention depot;
    private final ConsulterLesReferentiels referentiels;

    public VersionsDePlanSignables(DepotPlansDIntervention depot, ConsulterLesReferentiels referentiels) {
        this.depot = depot;
        this.referentiels = referentiels;
    }

    /** L'identifiant de document d'une version de plan. */
    public static String identifiant(UUID plan, int numero) {
        return plan + "-v" + numero;
    }

    @Override
    public TypeDeDocument type() {
        return TYPE;
    }

    @Override
    public String libelle() {
        return "Version de plan d'intervention";
    }

    /**
     * Les types de plan du référentiel de l'établissement (PI, PSI, PTI…) : chacun peut recevoir son propre circuit
     * de signatures (addenda 1 Q18, ADR-0173). Un type désactivé reste proposé, marqué tel, pour relire sa règle.
     */
    @Override
    public List<DeclinaisonOfferte> declinaisons(IdentifiantEtablissement etablissement) {
        return referentiels.referentiel(etablissement, TypeDePlan.REFERENTIEL).valeurs().stream()
                .map(TypeDePlan::depuis)
                .map(type -> new DeclinaisonOfferte(new Declinaison(type.id().valeur().toString()), type.libelle(),
                        type.estActif()))
                .toList();
    }

    @Override
    public Optional<DocumentSignable> document(ContexteAutorisation contexte, IdentifiantUsager usager,
                                               String identifiant) {
        Matcher lu = IDENTIFIANT.matcher(identifiant);
        if (!lu.matches()) {
            return Optional.empty();
        }
        int numero = Integer.parseInt(lu.group(2));
        return depot.parIdentifiant(contexte.etablissement(), UUID.fromString(lu.group(1)))
                .filter(plan -> plan.etablissement().equals(contexte.etablissement()) && plan.usager().equals(usager))
                .flatMap(plan -> plan.versions().stream().filter(version -> version.numero() == numero).findFirst()
                        .map(version -> document(plan, version, identifiant)));
    }

    /**
     * La version, déclinée par le type du plan (sa règle propre, ADR-0173), et dite remplacée dès qu'une version plus
     * récente existe : son circuit s'interrompt, et c'est la nouvelle qui se signe, depuis le début du circuit.
     */
    private static DocumentSignable document(PlanDIntervention plan, VersionDuPlan version, String identifiant) {
        String titre = "%s — version %d".formatted(plan.entete().designation().titre(), version.numero());
        boolean remplacee = plan.versions().stream().anyMatch(autre -> autre.numero() > version.numero());
        return new DocumentSignable(new DocumentSignable.Reference(TYPE, identifiant), plan.etablissement(),
                plan.usager(), version.auteur(), titre, canonique(plan, version),
                new Declinaison(plan.entete().designation().type().valeur().toString()), remplacee);
    }

    private static String canonique(PlanDIntervention plan, VersionDuPlan version) {
        FormeCanonique forme = FormeCanonique.de(TYPE)
                .ligne("plan", plan.identifiant())
                .ligne("usager", plan.usager().valeur())
                .ligne("type", plan.entete().designation().type().valeur())
                .ligne("titre", plan.entete().designation().titre())
                .ligne("version", version.numero())
                .ligne("enVigueurLe", version.enVigueurLe())
                .ligne("auteur", version.auteur())
                .ligne("enregistreeA", version.enregistreeA())
                .ligne("motif", version.motif());
        int rang = 0;
        for (ElementDuPlan element : version.elements()) {
            rang++;
            element(forme, "element." + rang + ".", element);
        }
        return forme.texte();
    }

    private static void element(FormeCanonique forme, String prefixe, ElementDuPlan element) {
        forme.ligne(prefixe + "cle", element.cle())
                .ligne(prefixe + "problematique", element.intention().problematique())
                .ligne(prefixe + "probleme", element.intention().problemeDeSante())
                .ligne(prefixe + "objectif", element.intention().objectif())
                .ligne(prefixe + "moyens", element.intention().moyens())
                .ligne(prefixe + "echeance", element.suivi().echeance())
                .ligne(prefixe + "attendu", element.suivi().resultats().attendu())
                .ligne(prefixe + "atteint", element.suivi().resultats().atteint())
                .ligne(prefixe + "etat", element.suivi().etat())
                .ligne(prefixe + "motifDeCessation", element.suivi().motifDeCessation());
        int rang = 0;
        for (Responsable responsable : element.responsables()) {
            rang++;
            forme.ligne(prefixe + "responsable." + rang, "%s|%s|%s".formatted(responsable.nature(),
                    responsable.reference() == null ? "" : responsable.reference(), responsable.libelle()));
        }
    }
}
