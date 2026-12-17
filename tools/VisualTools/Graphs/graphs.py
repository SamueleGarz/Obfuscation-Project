import json
import math
import matplotlib.pyplot as plt
import numpy as np
from os import listdir

DIR="../../../data/Outputs/Detection/"

# get the latest json
jsonFiles=[name.split(".")[0] for name in listdir(DIR)]

#as long as the naming convention is correct this should return the latest file
file=max(jsonFiles)

with open(DIR+file+".json") as f:
    d=json.load(f)

distributions={}

if( "DetectionResults" in d):
    for entry in d["DetectionResults"]:
        if("resultList" in entry):
            for result in entry["resultList"]:
                if("score" in result and "source" in result):
                    key=int(result["score"])
                    source=result["source"]
                    if(source in distributions):
                        if(key in distributions[source]):
                            distributions[source][key]+=1
                        else:
                            distributions[source][key]=1
                    else:
                        distributions[source]={}
                        distributions[source][key]=1

fig = plt.figure(figsize=(21,10))
total_sources=len(distributions)
columns=2
rows=math.ceil(total_sources/columns)

for source,count in zip(distributions.keys(),range(1,total_sources+1)):
    keys=np.array([k for k in distributions[source]])
    counts=np.array(list(distributions[source].values()))

    ax=fig.add_subplot(rows, columns, count)

    dist=np.zeros(101,dtype=int)
    dist[keys]=counts
    ax.bar(np.arange(101),dist)
    ax.set_xlim(0,100)
    ax.set_title(source)
    ax.set_xlabel("Values")
    ax.set_ylabel("Counts")


fig.tight_layout()
plt.show()




# plt.show()