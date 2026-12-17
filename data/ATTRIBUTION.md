# Data attribution

## Trails: OpenStreetMap

`bundle/trails.json` is a **derived database** of OpenStreetMap data (route relations and the
nearby features used for tags). The data is © OpenStreetMap contributors and available under the
[Open Database Licence (ODbL) 1.0](https://opendatacommons.org/licenses/odbl/1-0/).

What the ODbL asks of anyone who uses this dataset, in this repository, in a fork or in an app:

1. **Attribute.** Show "© OpenStreetMap contributors" with a link to
   <https://www.openstreetmap.org/copyright> wherever the trails are shown. The apps display the
   `attribution` string stored in `trails.json`; keep it.
2. **Share alike.** If you publish a database built from this one (adding or changing trails, say),
   release it under the ODbL too. Producing works from it, such as an app screen or a rendered map,
   is not a derivative database and needs no particular licence beyond the attribution.
3. **Keep it open.** Do not apply technical restrictions that stop others from using the data on
   the same terms.

The summaries, tags and difficulty ratings were produced by `tools/dataset` from facts (length,
climb, nearby features) and are part of the same derived database. The text of OSM `description`
tags is not used.

## Elevation: Open-Meteo and Copernicus DEM

Elevation profiles come from the [Open-Meteo Elevation API](https://open-meteo.com/en/docs/elevation-api),
which serves the **Copernicus DEM GLO-90** (about 90 m resolution):
© DLR e.V. 2010-2014 and © Airbus Defence and Space GmbH 2014-2018, provided under COPERNICUS by
the European Union and ESA; all rights reserved. Copernicus data is available under a free,
full and open licence. Open-Meteo's data is licensed CC BY 4.0
(<https://open-meteo.com/en/licence>).

The API's free tier is for non-commercial use; regenerating the dataset only needs it once, and
responses are cached locally.
