async function Log(stack, level, pkg, message) {
    const url = "http://4.224.186.213/evaluation-service/logs";
    
    const token = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJNYXBDbGFpbXMiOnsiYXVkIjoiaHR0cDovLzIwLjI0NC41Ni4xNDQvZXZhbHVhdGlvbi1zZXJ2aWNlIiwiZW1haWwiOiJzaGl2YW5naXNpbmdoNDM1MEBnbWFpbC5jb20iLCJleHAiOjE3ODA0NjY1MTYsImlhdCI6MTc4MDQ2NTYxNiwiaXNzIjoiQWZmb3JkIE1lZGljYWwgVGVjaG5vbG9naWVzIFByaXZhdGUgTGltaXRlZCIsImp0aSI6IjE0ZjZkYjRkLWEyMDgtNGM1OC1iNjg2LTFiYzBiMmExOTk3MiIsImxvY2FsZSI6ImVuLUlOIiwibmFtZSI6InNoaXZhbmdpIHNpbmdoIiwic3ViIjoiMTVhZGYxYWYtOTM5MC00MDM3LWE0ZDAtMzMyNWJjN2MyOTIxIn0sImVtYWlsIjoic2hpdmFuZ2lzaW5naDQzNTBAZ21haWwuY29tIiwibmFtZSI6InNoaXZhbmdpIHNpbmdoIiwicm9sbE5vIjoiMjMwMjkwMTUyMDE3MCIsImFjY2Vzc0NvZGUiOiJzZFdXZ2MiLCJjbGllbnRJRCI6IjE1YWRmMWFmLTkzOTAtNDAzNy1hNGQwLTMzMjViYzdjMjkyMSIsImNsaWVudFNlY3JldCI6IlFZWXdIclFhZUhRR3N4Z3oifQ.0ODBdjBjJsaLiOsow5ZIUpyYlvJbxkUn_Z1hxap_lbY"; 

    const payload = {
        stack: stack,
        level: level,
        package: pkg,
        message: message
    };

    try {
        const response = await fetch(url, {
            method: "POST",
            headers: {
                "Authorization": `Bearer ${token}`,
                "Content-Type": "application/json"
            },
            body: JSON.stringify(payload)
        });

        const data = await response.json();
        console.log("Evaluation server response:", data);
    } catch (error) {
        console.error("Error pushing log to server:", error);
    }
}

module.exports = { Log };

Log("backend", "debug", "db", "Testing connection from local machine setup.");