# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-423-appliquer-le-plan-de-routes.md
Fonctionnalité: Appliquer le plan de routes aux assignations (Devis 6.5, US-423)
  Chaque intervention placée sur la route d'un intervenant lui revient; celui qui la tenait en est retiré. Rien
  n'est deviné : une intervention conjointe, commencée ou qui n'est plus prévue reste telle quelle, avec sa raison.

  Scénario: CE-01 — une intervention sans intervenant est confiée à celui de la route
    Étant donné une visite prévue que personne ne tient
    Et un plan qui la met sur la route de "inf.a"
    Quand le plan est appliqué
    Alors la visite revient à "inf.a", sans intervenant retiré

  Scénario: CE-02 — une intervention change de mains
    Étant donné une visite prévue tenue par "inf.b"
    Et un plan qui la met sur la route de "inf.a"
    Quand le plan est appliqué
    Alors la visite revient à "inf.a", et "inf.b" en est retiré

  Scénario: CE-03 — ce qui ne change pas n'est pas appliqué
    Étant donné une visite prévue tenue par "inf.a"
    Et un plan qui la met sur la route de "inf.a"
    Quand le plan est appliqué
    Alors rien ne change

  Scénario: CE-04 — une intervention conjointe reste telle quelle
    Étant donné une visite prévue tenue par "inf.a,inf.b"
    Et un plan qui la met sur la route de "inf.c"
    Quand le plan est appliqué
    Alors rien ne change
    Et la visite est laissée telle quelle : "Intervention conjointe : à réaffecter à la main."

  Scénario: CE-10 — une intervention commencée reste telle quelle
    Étant donné une visite commencée tenue par "inf.b"
    Et un plan qui la met sur la route de "inf.a"
    Quand le plan est appliqué
    Alors rien ne change
    Et la visite est laissée telle quelle : "L'intervention est déjà commencée."
