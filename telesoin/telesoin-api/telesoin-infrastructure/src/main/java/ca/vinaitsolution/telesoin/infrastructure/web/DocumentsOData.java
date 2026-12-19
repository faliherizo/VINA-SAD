package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.domain.analytique.CatalogueAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.Cellule;
import ca.vinaitsolution.telesoin.domain.analytique.ColonneAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.NatureDeColonne;
import ca.vinaitsolution.telesoin.domain.analytique.VueAnalytique;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import java.util.List;

/**
 * Les documents du flux OData v4 (critère 11.3, ADR-0098) : document de service, métadonnées CSDL, page d'un
 * ensemble et erreur — au format JSON « odata.metadata=minimal » et XML CSDL 4.0 que lisent Power BI et Excel.
 */
final class DocumentsOData {

    /** Clé de chaque entité : son rang dans la lecture, les vues analytiques n'ayant pas de clé naturelle. */
    static final String CLE = "rang";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private DocumentsOData() {
    }

    static String service(String racine, CatalogueAnalytique catalogue) {
        ObjectNode document = JSON.createObjectNode().put("@odata.context", racine + "/$metadata");
        ArrayNode ensembles = document.putArray("value");
        catalogue.vues().forEach(vue -> ensembles.addObject().put("name", vue.nom()).put("kind", "EntitySet")
                .put("url", vue.nom()));
        return ecrire(document);
    }

    static String metadonnees(String domaine, CatalogueAnalytique catalogue) {
        StringBuilder xml = new StringBuilder("""
                <?xml version="1.0" encoding="UTF-8"?>
                <edmx:Edmx xmlns:edmx="http://docs.oasis-open.org/odata/ns/edmx" Version="4.0">
                  <edmx:Reference Uri="https://oasis-tcs.github.io/odata-vocabularies/vocabularies/Org.OData.Core.V1.xml">
                    <edmx:Include Namespace="Org.OData.Core.V1" Alias="Core"/>
                  </edmx:Reference>
                  <edmx:DataServices>
                """);
        xml.append("    <Schema xmlns=\"http://docs.oasis-open.org/odata/ns/edm\" Namespace=\"").append(domaine)
                .append("\">\n");
        for (VueAnalytique vue : catalogue.vues()) {
            xml.append("      <EntityType Name=\"").append(vue.nom()).append("\">\n")
                    .append("        <Key><PropertyRef Name=\"").append(CLE).append("\"/></Key>\n")
                    .append("        <Property Name=\"").append(CLE).append("\" Type=\"Edm.Int64\" Nullable=\"false\"/>\n");
            for (ColonneAnalytique colonne : vue.colonnes()) {
                xml.append("        <Property Name=\"").append(colonne.nom()).append("\" Type=\"")
                        .append(type(colonne.nature())).append("\">")
                        .append(description(colonne.description())).append("</Property>\n");
            }
            xml.append("        ").append(description(vue.description())).append("\n      </EntityType>\n");
        }
        xml.append("      <EntityContainer Name=\"Analytique\">\n");
        catalogue.vues().forEach(vue -> xml.append("        <EntitySet Name=\"").append(vue.nom())
                .append("\" EntityType=\"").append(domaine).append('.').append(vue.nom()).append("\"/>\n"));
        return xml.append("      </EntityContainer>\n    </Schema>\n  </edmx:DataServices>\n</edmx:Edmx>\n")
                .toString();
    }

    /**
     * @param premier rang de la première ligne moins un : le décalage de la page
     * @param suivante adresse de la page suivante, ou {@code null} à la dernière
     */
    static String page(String racine, String ensemble, List<String> selection, long premier, List<String> entetes,
                       List<List<Cellule>> lignes, String suivante) {
        String contexte = racine + "/$metadata#" + ensemble
                + (selection.isEmpty() ? "" : "(" + String.join(",", selection) + ")");
        ObjectNode document = JSON.createObjectNode().put("@odata.context", contexte);
        ArrayNode valeurs = document.putArray("value");
        for (int rang = 0; rang < lignes.size(); rang++) {
            ObjectNode entite = valeurs.addObject().put(CLE, premier + rang + 1);
            List<Cellule> ligne = lignes.get(rang);
            for (int colonne = 0; colonne < entetes.size(); colonne++) {
                valeur(entite, entetes.get(colonne), ligne.get(colonne));
            }
        }
        if (suivante != null) {
            document.put("@odata.nextLink", suivante);
        }
        return ecrire(document);
    }

    static String erreur(String code, String message) {
        ObjectNode document = JSON.createObjectNode();
        document.putObject("error").put("code", code).put("message", message);
        return ecrire(document);
    }

    static String type(NatureDeColonne nature) {
        return switch (nature) {
            case TEXTE -> "Edm.String";
            case NOMBRE -> "Edm.Decimal";
            case DATE -> "Edm.Date";
            case INSTANT -> "Edm.DateTimeOffset";
            case BOOLEEN -> "Edm.Boolean";
        };
    }

    private static void valeur(ObjectNode entite, String nom, Cellule cellule) {
        switch (cellule) {
            case Cellule.Nombre nombre -> entite.put(nom, nombre.valeur());
            case Cellule.Booleen booleen -> entite.put(nom, booleen.valeur());
            case Cellule.Vide vide -> entite.putNull(nom);
            default -> entite.put(nom, cellule.enTexte());
        }
    }

    private static String description(String texte) {
        return "<Annotation Term=\"Core.Description\" String=\"" + xml(texte) + "\"/>";
    }

    private static String xml(String texte) {
        return texte.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private static String ecrire(ObjectNode document) {
        return document.toString();
    }
}
