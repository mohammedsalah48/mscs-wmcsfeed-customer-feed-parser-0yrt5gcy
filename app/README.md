# WMCSFeed — customer feed parser

Package `WMCSFeed`, service `wmcs.feed.customer:parseCustomerFeed`.

Takes pipe-delimited customer rows and returns a JSON document with the accepted rows, the rejected
rows and the reasons, plus counts. Nothing is written anywhere: the flow returns the JSON in the
pipeline so you decide what to do with it.

## Files

| path | what it is |
| --- | --- |
| `manifest.v3` | package manifest (name, version, dependency on WmPublic) |
| `ns/wmcs/feed/customer/parseCustomerFeed/flow.xml` | the flow service: guard, call, branch on error |
| `ns/wmcs/feed/customer/parseCustomerFeed/node.ndf` | the service signature (inputs and outputs) |
| `code/source/wmcs/feed/customer/FeedParser.java` | the parsing and validation logic, no webMethods imports |
| `code/source/wmcs/feed/customer/ParseCustomerFeedService.java` | the IS Java service wrapper (IData) |
| `test/customers.txt` | a feed with three good rows and three bad ones |
| `test/expected.json` | exactly what the parser must return for that feed |

## Row format

`id|name|email|balance|status`

- `id` digits only
- `name` not empty
- `email` exactly one `@`, with a dot in the domain
- `balance` a decimal, negative allowed
- `status` ACTIVE, SUSPENDED or CLOSED

A row that breaks any rule goes to `rejected` with its line number and the reason, and the rest of
the feed still processes.

## Install

1. Copy the folder as `WMCSFeed` into `<Integration Server>/packages/`.
2. Make sure `code/source` is where your IS expects Java sources, and build `ParseCustomerFeedService.java`
   against your own `wm-isclient.jar` (the wrapper imports `com.wm.data`).
3. Restart the package or reload it in Administrator, then confirm `wmcs.feed.customer:parseCustomerFeed`
   appears in Designer with the two input fields and three output fields from `node.ndf`.
4. Call it with `feedContent` set to the raw text of `test/customers.txt` and compare `customerJson`
   with `test/expected.json`.

## What was verified, and what was not

Verified here, with the JDK: `FeedParser.java` compiles, runs on `test/customers.txt`, and its output
is byte-identical to `test/expected.json` (3 accepted, 3 rejected with reasons). The three XML files
parse as well-formed XML.

Not verified: anything that needs a running Integration Server. There is no licensed IS on our side,
so `flow.xml` and `node.ndf` are generated artifacts for Designer to import — open them in Designer
and let it regenerate the node before you rely on them. `ParseCustomerFeedService.java` was not
compiled here because it needs the webMethods client jars.

## Not covered by this package

No Trading Networks document types, no MWS process, no Broker/UM channel and no API Gateway policy are
included. This package is the parsing service only; say the word and the next package adds the TN
document type and the processing rule that consumes this JSON.
