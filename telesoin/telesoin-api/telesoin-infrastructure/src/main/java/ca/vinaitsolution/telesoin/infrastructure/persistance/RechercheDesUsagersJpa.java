package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.usager.CriteresDeRecherche;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;

/**
 * La recherche d'usagers par critères distincts (critère 3.3; ADR-0229), en Criteria JPA : chaque critère donné
 * ajoute sa condition, et aucune saisie n'entre dans le texte de la requête — toutes passent en paramètres. Le nom, le
 * prénom et l'adresse se cherchent par leur début, jokers échappés, sans égard aux accents (US-601,
 * {@link PliageDesAccents}); le numéro de dossier, l'adresse et l'identifiant source, qui sont à la fiche, se
 * cherchent par sous-requête.
 */
final class RechercheDesUsagersJpa {

    private static final char ECHAPPEMENT = '\\';

    private final EntityManager entites;

    RechercheDesUsagersJpa(EntityManager entites) {
        this.entites = entites;
    }

    Page<IdentifiantUsager> rechercher(IdentifiantEtablissement etablissement, CriteresDeRecherche criteres,
                                       Pagination pagination) {
        CriteriaBuilder cb = entites.getCriteriaBuilder();
        CriteriaQuery<Long> compte = cb.createQuery(Long.class);
        Root<UsagerJpa> comptes = compte.from(UsagerJpa.class);
        compte.select(cb.count(comptes)).where(conditions(cb, compte, comptes, etablissement, criteres));
        long total = entites.createQuery(compte).getSingleResult();

        CriteriaQuery<UUID> page = cb.createQuery(UUID.class);
        Root<UsagerJpa> u = page.from(UsagerJpa.class);
        page.select(u.get("identifiant")).where(conditions(cb, page, u, etablissement, criteres))
                .orderBy(cb.asc(u.get("nom")), cb.asc(u.get("prenom")), cb.asc(u.get("identifiant")));
        List<IdentifiantUsager> trouves = entites.createQuery(page).setFirstResult(pagination.decalage())
                .setMaxResults(pagination.taillePage()).getResultList().stream().map(IdentifiantUsager::new).toList();
        return new Page<>(trouves, pagination.numeroPage(), pagination.taillePage(), total);
    }

    private static Predicate[] conditions(CriteriaBuilder cb, CriteriaQuery<?> requete, Root<UsagerJpa> u,
                                          IdentifiantEtablissement etablissement, CriteresDeRecherche criteres) {
        List<Predicate> conditions = new ArrayList<>();
        conditions.add(cb.equal(u.get("etablissement"), etablissement.code()));
        criteres.nom().ifPresent(nom -> conditions.add(commencePar(cb, u.get("nom"), nom)));
        criteres.prenom().ifPresent(prenom -> conditions.add(commencePar(cb, u.get("prenom"), prenom)));
        criteres.dateDeNaissance().ifPresent(date -> conditions.add(cb.equal(u.get("dateDeNaissance"), date)));
        criteres.nam().ifPresent(nam -> conditions.add(cb.equal(u.get("nam"), nam)));
        criteres.numeroDeDossier().ifPresent(numero -> conditions.add(cb.exists(aLaFiche(cb, requete, u,
                FicheUsagerJpa.class, f -> cb.equal(f.get("numeroDossier"), numero)))));
        criteres.adresse().ifPresent(adresse -> conditions.add(cb.exists(aLaFiche(cb, requete, u,
                AdresseDeLaFicheJpa.class, a -> adresseCommencePar(cb, a, adresse)))));
        criteres.identifiantSource().ifPresent(valeur -> conditions.add(cb.exists(aLaFiche(cb, requete, u,
                IdentifiantSourceDeLaFicheJpa.class, s -> cb.equal(s.get("valeur"), valeur)))));
        return conditions.toArray(Predicate[]::new);
    }

    /* Une ligne de la fiche de cet usager, dans son établissement, qui remplit la condition. */
    private static <T> Subquery<Integer> aLaFiche(CriteriaBuilder cb, CriteriaQuery<?> requete, Root<UsagerJpa> u,
                                                  Class<T> table, Function<Root<T>, Predicate> condition) {
        Subquery<Integer> sous = requete.subquery(Integer.class);
        Root<T> ligne = sous.from(table);
        return sous.select(cb.literal(1)).where(cb.equal(ligne.get("usagerId"), u.get("identifiant")),
                cb.equal(ligne.get("etablissement"), u.get("etablissement")), condition.apply(ligne));
    }

    private static Predicate adresseCommencePar(CriteriaBuilder cb, Root<AdresseDeLaFicheJpa> a, String adresse) {
        String motif = prefixe(PliageDesAccents.plier(adresse));
        String codePostal = prefixe(adresse.replace(" ", "").toUpperCase(Locale.ROOT));
        return cb.or(cb.like(plie(cb, a.get("adresseCivique")), motif, ECHAPPEMENT),
                cb.like(plie(cb, a.get("municipalite")), motif, ECHAPPEMENT),
                cb.like(cb.function("replace", String.class, a.get("codePostal"), cb.literal(" "), cb.literal("")),
                        codePostal, ECHAPPEMENT));
    }

    private static Predicate commencePar(CriteriaBuilder cb, Expression<String> colonne, String terme) {
        return cb.like(plie(cb, colonne), prefixe(PliageDesAccents.plier(terme)), ECHAPPEMENT);
    }

    /* lower(translate(colonne, accentuées, de base)) : la même table que PliageDesAccents en SQL. */
    private static Expression<String> plie(CriteriaBuilder cb, Expression<String> colonne) {
        return cb.lower(cb.function("translate", String.class, colonne, cb.literal(PliageDesAccents.ACCENTUEES),
                cb.literal(PliageDesAccents.DE_BASE)));
    }

    private static String prefixe(String texte) {
        return texte.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}
