MyFormat module examples
========================

Examples in this source directory corresponds to API from Prowide Integrator MyFormat module.

To run this examples you need a license or trial of Prowide Integrator including the MyFormat module. For additional
information please check: https://www.prowidesoftware.com/products/integrator/my-format

Spreadsheet driven examples
---------------------------

These load their mapping rules from a spreadsheet in `src/main/resources/myformat/`. One sheet is one mapping table,
and one example class loads one sheet.

| Spreadsheet    | Sheet          | Example                 | Shows                                               |
|----------------|----------------|-------------------------|-----------------------------------------------------|
| `json2mt.xls`  | `SIMPLE`       | `Json2MtExample1`       | flat JSON to MT, transformations, `UPDATE` mode      |
|                | `INDEX`        | `Json2MtExample2`       | source array addressed by literal position           |
|                | `SEQUENCE`     | `Json2MtExample3`       | repetitive sequences via `foreach`, typed `MtWriter` |
|                | `REP_SEQ`      | `Json2MtExample5`       | sequences nested three levels deep                   |
| `json2mx.xls`  | `SIMPLE`       | `Json2MxExample1`       | nested arrays driving repetitive MX elements         |
|                | `PATH`         | `Json2MxExample2`       | source path aliases via `pathNames`                  |
|                | `REPLICATED`   | `Json2MxExample3`       | uppercase placeholders replicate the parent value    |
|                | `REP_VALUESET` | `Json2MxExample4`       | value set selector `[*]` feeding the repetition      |
| `mx2json.xls`  | `SIMPLE`       | `Mx2JsonExample1`       | absolute selectors, indexed and non indexed mixed    |
|                | `RELATIVE`     | `Mx2JsonExample2`       | the `//` shorthand, same result as `SIMPLE`          |
|                | `FOREACH`      | `Mx2JsonExample3`       | `FOREACH` keeps every repetition as its own entry    |
|                | `FOREACH_REL`  | *(reference only)*      | `FOREACH` written with the `//` shorthand            |
| `mt2json.xls`  | `SIMPLE`       | `Mt2JsonExcelExample`   | MT to JSON driven by a spreadsheet                   |
| `csv2mt.xls`   | `example1`     | `Csv2MtExample1`        | CSV to MT                                            |
| `csv2mx.xls`   | `example1..4`  | `Csv2MxExample1..4`     | CSV to MX                                            |
| `mt2csv.xls`   | `example 1..2` | `Mt2CsvExample1..2`     | MT to CSV                                            |
| `xml2mt.xls`   | `example1..2`  | `Xml2MtExample1..2`     | XML to MT                                            |
| `MT940/*.xls`  | `Mapping`      | `Csv2MT940`, `MT9402Csv`| CSV to and from MT940                                |

`Mx2JsonExample1` and `Mx2JsonExample2` run the same input through two sheets that differ only in selector syntax, so
their output is identical on purpose. `FOREACH_REL` has no example class for the same reason: run every sheet of
`mx2json.xls` against one input and `SIMPLE` equals `RELATIVE`, and `FOREACH` equals `FOREACH_REL`. The absolute
versus relative syntax makes no difference to the result, so it is demonstrated once, by `Mx2JsonExample2`.

Programmatic examples
---------------------

These build the mapping rules in code instead of loading a spreadsheet: `Csv2MtExample2`, `Csv2MxExample5`,
`Json2MtExample4`, `Mt2CsvProgrammaticExample`, `Mt2JsonExample1`, `Mt2JsonExample2`, `Mt2MxExample`,
`Mx2CsvExample`, `Mx2MtMyFormatExample`, `TransformationsShowcaseExample` (a tour of the transformation
functions using the verbose execution log), `CustomTransformerExample`, `FixedLen2MxExample`,
`Mx2FixedLenExample` and `MxBuilderExample`. `Csv2MxExample1` and `Csv2MxExample3` do both, loading a sheet
and then adding rules in code.

Other table sources
-------------------

The same four column table can be kept outside a spreadsheet: `MappingTableCsvLoaderExample` loads it from
plain CSV text and `MappingTableDatabaseExample` from a database (`pw_mapping_rule` table, in-memory Derby in
the example). `ConditionalMappingExample` shows how to express conditions in a table of any of these sources:
there is no conditions column, guards in the transformation pipeline decide which rule writes.

Removing elements
-----------------

The `DELETE` write mode (MyFormat 10.3.19 or later) removes elements from the target. The target cell locates the
element and the source with its transformations is an optional guard: a blank source deletes unconditionally.
`MtDeleteExample`, `MxDeleteExample` and `JsonDeleteExample` enable `seedFromSource`, so the output is a copy of
the source minus the deleted fields, elements or members; the MT one prints the per rule deleted count from the
verbose execution log. `CreateThenDeleteExample` builds a new MT from JSON and removes a field created by an
earlier rule when a condition spanning two source values holds.

Distributed ledger instructions
-------------------------------

`Mx2JsonLedgerTransferExample` (MyFormat 10.3.21 or later) maps a pacs.008 into a JSON transfer instruction for a
ledger platform. The wallet addresses, the token and the network are not in the pacs.008: the application supplies
them as runtime variables with `TranslationOptions.variables`. `Json2MxLedgerStatusExample` is the way back: it maps
the ledger event into a pacs.002, running two tables on the same writer, one reading the original pacs.008 and one
reading the event.

The JSON structures are illustrative and have to be adapted to the platform in use. The examples convert messages
only, they do not connect to a ledger.

FIX messages
------------

`Fix2MxSettlementExample` (MyFormat 10.3.22 or later) maps a FIX ExecutionReport, in the tag=value encoding, into a
sese.023 settlement instruction. The fields are selected by tag number, without a data dictionary. The settlement data
that FIX does not carry is supplied by the application as runtime variables, and the side of the trade decides whether
the securities are received or delivered.
