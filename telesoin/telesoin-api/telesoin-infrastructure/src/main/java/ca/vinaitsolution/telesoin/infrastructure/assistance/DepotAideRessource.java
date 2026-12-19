package ca.vinaitsolution.telesoin.infrastructure.assistance;

import ca.vinaitsolution.telesoin.domain.documentation.ArticleDAide;
import ca.vinaitsolution.telesoin.domain.documentation.DepotAide;
import ca.vinaitsolution.telesoin.domain.documentation.RattachementDAide;
import ca.vinaitsolution.telesoin.domain.documentation.SectionDAide;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.Surface;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.StreamSupport;

/**
 * Mode d'emploi lu depuis les ressources, un fichier par module, au démarrage (FONC-S10).
 *
 * <p>Le corpus est une donnée, non du code : il se relit, se corrige et se traduit sans
 * recompilation, et une équipe clinique peut en proposer une correction sans ouvrir un fichier
 * Java. Il est découpé <strong>par module</strong> — {@code aide/modules/<module>.json} — parce
 * que c'est l'unité que l'établissement active : un module retiré emporte sa documentation avec
 * lui, et deux équipes qui documentent deux modules n'écrivent pas dans le même fichier.
 *
 * <p>Chaque fichier porte trois rubriques : les <em>écrans</em> du module (une section par écran
 * du plan de navigation), les <em>parcours</em> d'un métier, et les <em>questions</em> courantes,
 * qui tiennent lieu de dépannage (Contrat 0.01.08 b).
 *
 * <p><strong>Un corpus illisible ou vide fait échouer le démarrage.</strong> Le repli sur un mode
 * d'emploi vide serait pire : l'écran d'aide s'ouvrirait sur rien, et le guide répondrait « je ne
 * trouve pas » à tout — deux symptômes que l'on mettrait des jours à rattacher à leur cause. Un
 * module sans fichier, lui, est admis : l'essai de couverture de la navigation refuse qu'un écran
 * reste sans section, ce qui suffit à empêcher l'oubli.
 *
 * <p><strong>Traductions</strong> (critère 1.2, ADR-0122) : {@code aide/<langue>/modules/<module>.json}, même
 * structure que le français. Une page (un module) non traduite est servie en français, et chaque article porte
 * la langue de son texte. Une langue qui n'est pas déclarée est servie en français. Une traduction illisible
 * fait échouer le démarrage, comme le français.
 */
public class DepotAideRessource implements DepotAide {

    private static final String RACINE = "/aide/";

    /** Le public des questions courantes, qui ne portent aucun rôle, dans la langue de la page. */
    private static final Map<String, String> POUR_TOUT_LE_MONDE = Map.of("fr", "Tout le monde", "en", "Everyone");

    private final Map<LangueDeLibelle, List<ArticleDAide>> articles = new TreeMap<>();

    public DepotAideRessource(ObjectMapper lecteur, Collection<CleDeModule> modules,
                              Collection<LangueDeLibelle> traductions) {
        this(lecteur, modules, traductions, RACINE);
    }

    DepotAideRessource(ObjectMapper lecteur, Collection<CleDeModule> modules,
                       Collection<LangueDeLibelle> traductions, String racine) {
        List<ArticleDAide> francais = new ArrayList<>();
        for (CleDeModule module : modules) {
            francais.addAll(lire(lecteur, module, racine + "modules/" + module.valeur() + ".json",
                    LangueDeLibelle.FRANCAIS));
        }
        if (francais.isEmpty()) {
            throw new IllegalStateException("Mode d'emploi vide : " + racine + "modules/");
        }
        articles.put(LangueDeLibelle.FRANCAIS, List.copyOf(francais));
        for (LangueDeLibelle langue : traductions) {
            List<ArticleDAide> traduits = new ArrayList<>();
            for (CleDeModule module : modules) {
                List<ArticleDAide> page = lire(lecteur, module,
                        racine + langue.code() + "/modules/" + module.valeur() + ".json", langue);
                traduits.addAll(page.isEmpty() ? duModule(francais, module) : page);
            }
            articles.putIfAbsent(langue, List.copyOf(traduits));
        }
    }

    @Override
    public List<ArticleDAide> articles(LangueDeLibelle langue) {
        return articles.getOrDefault(langue, articles.get(LangueDeLibelle.FRANCAIS));
    }

    private static List<ArticleDAide> duModule(List<ArticleDAide> articles, CleDeModule module) {
        return articles.stream().filter(article -> article.rattachement().module().equals(module)).toList();
    }

    private static List<ArticleDAide> lire(ObjectMapper lecteur, CleDeModule module,
                                           String chemin, LangueDeLibelle langue) {
        try (InputStream flux = DepotAideRessource.class.getResourceAsStream(chemin)) {
            if (flux == null) {
                return List.of();
            }
            return articlesDu(lecteur.readTree(flux), module, langue);
        } catch (IOException | RuntimeException erreur) {
            throw new IllegalStateException("Mode d'emploi illisible : " + chemin, erreur);
        }
    }

    private static List<ArticleDAide> articlesDu(JsonNode fichier, CleDeModule module, LangueDeLibelle langue) {
        List<ArticleDAide> lus = new ArrayList<>();
        for (JsonNode ecran : fichier.path("ecrans")) {
            RattachementDAide rattachement = RattachementDAide.aLEcran(module,
                    Surface.valueOf(ecran.path("surface").asString()), ecran.path("chemin").asString());
            lus.add(new ArticleDAide(rattachement, section(ecran), langue));
        }
        for (JsonNode parcours : fichier.path("parcours")) {
            lus.add(new ArticleDAide(RattachementDAide.auModule(module), section(parcours), langue));
        }
        for (JsonNode question : fichier.path("questions")) {
            // Les questions courantes ne portent aucun rôle : elles valent pour tout le monde.
            lus.add(new ArticleDAide(RattachementDAide.auModule(module), new SectionDAide(
                    question.path("question").asString(), POUR_TOUT_LE_MONDE.getOrDefault(langue.code(), "Tout le monde"),
                    List.of(), question.path("reponse").asString()), langue));
        }
        return lus;
    }

    /**
     * Une section par écran ou par parcours, non une par étape.
     *
     * <p>Découper à l'étape produirait des fragments qui ne se comprennent pas seuls — « Ouvrir son
     * épisode de suivi » ne veut rien dire sans ce qui précède — et un guide automatisé citerait
     * alors une étape sans son contexte, ce qui est la manière la plus discrète de faire dire au
     * mode d'emploi le contraire de ce qu'il dit.
     */
    private static SectionDAide section(JsonNode noeud) {
        StringBuilder contenu = new StringBuilder();
        for (JsonNode etape : noeud.path("etapes")) {
            contenu.append(etape.path("titre").asString())
                    .append(" — ")
                    .append(etape.path("texte").asString())
                    .append('\n');
        }
        return new SectionDAide(noeud.path("titre").asString(), noeud.path("pourQui").asString(""),
                roles(noeud.path("roles")), contenu.toString().strip());
    }

    private static List<Role> roles(JsonNode noeud) {
        return StreamSupport.stream(noeud.spliterator(), false)
                .map(valeur -> Role.valueOf(valeur.asString()))
                .toList();
    }
}
